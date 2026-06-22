package com.careeros.domain.job.service;

import com.careeros.domain.job.dto.NormalizedJobData;
import com.careeros.domain.job.entity.*;
import com.careeros.domain.job.event.JobNormalizedEvent;
import com.careeros.domain.job.repository.JobRepository;
import com.careeros.domain.job.repository.RawJobRepository;
import com.careeros.global.ai.AiStructuredExtractor;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class JobNormalizationServiceImpl implements JobNormalizationService {

    private final RawJobRepository rawJobRepository;
    private final JobRepository jobRepository;
    private final AiStructuredExtractor aiExtractor;
    private final ApplicationEventPublisher eventPublisher;
    private final MeterRegistry meterRegistry;

    @Override
    public void normalize(String rawJobId) {
        RawJob rawJob = rawJobRepository.getByIdOrThrow(rawJobId);

        rawJob.markNormalizationInProgress();
        rawJobRepository.save(rawJob);

        try {
            NormalizedJobData data = aiExtractor.normalizeJob(
                    rawJob.getTitle(), rawJob.getDescription(), rawJob.getCountry());

            Job job = upsertJob(rawJob, data);

            rawJob.markNormalized();
            rawJobRepository.save(rawJob);

            eventPublisher.publishEvent(new JobNormalizedEvent(job.getId(), rawJobId, rawJob.getSource().name()));
            log.debug("Job normalized: rawJobId={} jobId={}", rawJobId, job.getId());
            meterRegistry.counter("careeros.normalization.total", "status", "success").increment();

        } catch (Exception e) {
            log.error("Job normalization failed: rawJobId={} reason={}", rawJobId, e.getMessage(), e);
            rawJob.markNormalizationFailed();
            rawJobRepository.save(rawJob);
            meterRegistry.counter("careeros.normalization.total", "status", "failure").increment();
        }
    }

    private Job upsertJob(RawJob rawJob, NormalizedJobData data) {
        RoleCategory roleCategory = parseEnum(RoleCategory.class, data.roleCategory(), RoleCategory.UNKNOWN);
        RemoteType remoteType = parseEnum(RemoteType.class, data.remoteType(), RemoteType.UNKNOWN);
        EmploymentType employmentType = parseEnum(EmploymentType.class, data.employmentType(), EmploymentType.UNKNOWN);
        ExperienceLevel experienceLevel = parseEnum(ExperienceLevel.class, data.experienceLevel(), ExperienceLevel.UNKNOWN);

        List<JobSkill> requiredSkills = data.requiredSkills().stream()
                .map(JobSkill::required)
                .toList();
        List<JobSkill> preferredSkills = data.preferredSkills().stream()
                .map(name -> JobSkill.of(name, 0.5))
                .toList();

        return jobRepository.findBySourceAndSourceJobId(rawJob.getSource().name(), rawJob.getSourceJobId())
                .map(existing -> {
                    existing.updateFromNormalization(roleCategory, remoteType, employmentType,
                            experienceLevel, requiredSkills, preferredSkills);
                    return jobRepository.save(existing);
                })
                .orElseGet(() -> jobRepository.save(Job.create(
                        rawJob.getId(),
                        rawJob.getSource(),
                        rawJob.getSourceJobId(),
                        rawJob.getSourceUrl(),
                        rawJob.getApplyUrl(),
                        rawJob.getTitle(),
                        rawJob.getCompanyName(),
                        rawJob.getDescription(),
                        roleCategory,
                        rawJob.getCountry(),
                        remoteType,
                        employmentType,
                        experienceLevel,
                        requiredSkills,
                        preferredSkills
                )));
    }

    private <T extends Enum<T>> T parseEnum(Class<T> type, String value, T fallback) {
        if (value == null || value.isBlank()) return fallback;
        try {
            return Enum.valueOf(type, value.toUpperCase());
        } catch (IllegalArgumentException e) {
            log.warn("Unknown enum value '{}' for {}, using fallback {}", value, type.getSimpleName(), fallback);
            return fallback;
        }
    }
}

package com.careeros.domain.job.service;

import com.careeros.domain.job.dto.NormalizedJobData;
import com.careeros.domain.job.entity.*;
import com.careeros.domain.job.event.JobNormalizedEvent;
import com.careeros.domain.job.repository.JobRepository;
import com.careeros.domain.job.repository.RawJobRepository;
import com.careeros.global.ai.AiStructuredExtractor;
import com.careeros.global.common.EnumUtils;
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
    private final DeterministicSkillExtractor skillExtractor;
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
            data = withDeterministicSkillFallback(data, rawJob);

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

    /** MatchCalculator gives a job with empty requiredSkills a neutral 50 on skillScore AND
     *  evidenceScore (70% of the weighted formula) — silently letting an AI extraction miss
     *  masquerade as an average, legitimate-looking match. Only fires when the AI genuinely
     *  returned nothing for BOTH fields; never overwrites skills the AI already found. */
    private NormalizedJobData withDeterministicSkillFallback(NormalizedJobData data, RawJob rawJob) {
        if (!data.requiredSkills().isEmpty() || !data.preferredSkills().isEmpty()) return data;

        List<String> fallbackSkills = skillExtractor.extractSkills(rawJob.getDescription());
        if (fallbackSkills.isEmpty()) return data;

        log.debug("Deterministic skill fallback populated {} skill(s) for rawJobId={}",
                fallbackSkills.size(), rawJob.getId());
        return new NormalizedJobData(data.roleCategory(), data.remoteType(), data.employmentType(),
                data.experienceLevel(), fallbackSkills, data.preferredSkills(), data.warnings());
    }

    private Job upsertJob(RawJob rawJob, NormalizedJobData data) {
        RoleCategory roleCategory = EnumUtils.parse(RoleCategory.class, data.roleCategory(), RoleCategory.UNKNOWN);
        RemoteType remoteType = EnumUtils.parse(RemoteType.class, data.remoteType(), RemoteType.UNKNOWN);
        EmploymentType employmentType = EnumUtils.parse(EmploymentType.class, data.employmentType(), EmploymentType.UNKNOWN);
        ExperienceLevel experienceLevel = EnumUtils.parse(ExperienceLevel.class, data.experienceLevel(), ExperienceLevel.UNKNOWN);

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

}

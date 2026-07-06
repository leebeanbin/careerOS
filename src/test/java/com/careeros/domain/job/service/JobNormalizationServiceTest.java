package com.careeros.domain.job.service;

import com.careeros.domain.job.dto.NormalizedJobData;
import com.careeros.domain.job.entity.*;
import com.careeros.domain.job.event.JobNormalizedEvent;
import com.careeros.domain.job.repository.JobRepository;
import com.careeros.domain.job.repository.RawJobRepository;
import com.careeros.global.ai.AiStructuredExtractor;
import com.careeros.global.exception.DomainException;
import com.careeros.global.exception.ErrorCode;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class JobNormalizationServiceTest {

    @Mock RawJobRepository rawJobRepository;
    @Mock JobRepository jobRepository;
    @Mock AiStructuredExtractor aiExtractor;
    @Mock DeterministicSkillExtractor skillExtractor;
    @Mock ApplicationEventPublisher eventPublisher;
    @Mock MeterRegistry meterRegistry;
    @InjectMocks JobNormalizationServiceImpl service;

    @BeforeEach
    void setUp() {
        Counter counter = mock(Counter.class);
        lenient().when(meterRegistry.counter(anyString(), any(String[].class))).thenReturn(counter);
    }

    private RawJob rawJob() {
        return RawJob.create(
                JobSource.GREENHOUSE, "src-001", "Backend Engineer",
                "Stripe", "We use Java and Kubernetes.", "US",
                "https://src", "https://apply", "hash-001", "{}");
    }

    private NormalizedJobData normalized() {
        return new NormalizedJobData(
                "BACKEND_ENGINEER", "REMOTE", "FULL_TIME", "MID",
                List.of("Java", "Spring Boot"), List.of("Kubernetes"), List.of()
        );
    }

    @Test
    void normalize_newJob_createsJobAndPublishesEvent() {
        RawJob raw = rawJob();
        when(rawJobRepository.getByIdOrThrow("raw-1")).thenReturn(raw);
        when(rawJobRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(aiExtractor.normalizeJob(any(), any(), any())).thenReturn(normalized());
        when(jobRepository.findBySourceAndSourceJobId("GREENHOUSE", "src-001")).thenReturn(Optional.empty());
        when(jobRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        service.normalize("raw-1");

        verify(jobRepository).save(any(Job.class));
        verify(rawJobRepository, atLeastOnce()).save(raw);

        ArgumentCaptor<Object> eventCaptor = ArgumentCaptor.forClass(Object.class);
        verify(eventPublisher).publishEvent(eventCaptor.capture());
        assertThat(eventCaptor.getValue()).isInstanceOf(JobNormalizedEvent.class);
    }

    @Test
    void normalize_existingJob_updatesSkillsAndCategories() {
        RawJob raw = rawJob();
        Job existing = Job.create("old-raw", JobSource.GREENHOUSE, "src-001",
                "https://src", "https://apply", "Backend Engineer", "Stripe", "desc",
                RoleCategory.UNKNOWN, "US", RemoteType.UNKNOWN, EmploymentType.UNKNOWN,
                ExperienceLevel.UNKNOWN, List.of(), List.of());

        when(rawJobRepository.getByIdOrThrow("raw-2")).thenReturn(raw);
        when(rawJobRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(aiExtractor.normalizeJob(any(), any(), any())).thenReturn(normalized());
        when(jobRepository.findBySourceAndSourceJobId("GREENHOUSE", "src-001")).thenReturn(Optional.of(existing));
        when(jobRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        service.normalize("raw-2");

        assertThat(existing.getRoleCategory()).isEqualTo(RoleCategory.BACKEND_ENGINEER);
        assertThat(existing.getRemoteType()).isEqualTo(RemoteType.REMOTE);
        assertThat(existing.getRequiredSkills()).hasSize(2);
        assertThat(existing.getPreferredSkills()).hasSize(1);
    }

    @Test
    void normalize_rawJobNotFound_throwsDomainException() {
        when(rawJobRepository.getByIdOrThrow("missing"))
                .thenThrow(new DomainException(ErrorCode.JOB_NOT_FOUND));

        org.assertj.core.api.Assertions.assertThatThrownBy(() -> service.normalize("missing"))
                .isInstanceOf(DomainException.class);
    }

    @Test
    void normalize_aiFails_marksRawJobFailed() {
        RawJob raw = rawJob();
        when(rawJobRepository.getByIdOrThrow("raw-3")).thenReturn(raw);
        when(rawJobRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(aiExtractor.normalizeJob(any(), any(), any())).thenThrow(new RuntimeException("AI timeout"));

        service.normalize("raw-3");

        assertThat(raw.getNormalizationStatus()).isEqualTo(JobNormalizationStatus.FAILED);
        verify(jobRepository, never()).save(any());
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    void normalize_aiReturnsEmptySkills_deterministicFallbackPopulatesRequiredSkills() {
        RawJob raw = rawJob();
        NormalizedJobData emptySkills = new NormalizedJobData(
                "BACKEND_ENGINEER", "REMOTE", "FULL_TIME", "MID", List.of(), List.of(), List.of());
        when(rawJobRepository.getByIdOrThrow("raw-5")).thenReturn(raw);
        when(rawJobRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(aiExtractor.normalizeJob(any(), any(), any())).thenReturn(emptySkills);
        when(skillExtractor.extractSkills(raw.getDescription())).thenReturn(List.of("Java", "Kubernetes"));
        when(jobRepository.findBySourceAndSourceJobId(any(), any())).thenReturn(Optional.empty());
        when(jobRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        service.normalize("raw-5");

        ArgumentCaptor<Job> jobCaptor = ArgumentCaptor.forClass(Job.class);
        verify(jobRepository).save(jobCaptor.capture());
        assertThat(jobCaptor.getValue().getRequiredSkills()).hasSize(2);
    }

    @Test
    void normalize_aiAlreadyPopulatedSkills_deterministicFallbackNotInvoked() {
        RawJob raw = rawJob();
        when(rawJobRepository.getByIdOrThrow("raw-6")).thenReturn(raw);
        when(rawJobRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(aiExtractor.normalizeJob(any(), any(), any())).thenReturn(normalized());
        when(jobRepository.findBySourceAndSourceJobId(any(), any())).thenReturn(Optional.empty());
        when(jobRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        service.normalize("raw-6");

        verify(skillExtractor, never()).extractSkills(any());
    }

    @Test
    void normalize_unknownEnumValue_fallsBackToUnknown() {
        RawJob raw = rawJob();
        NormalizedJobData badData = new NormalizedJobData(
                "INVALID_ROLE", "INVALID_REMOTE", "INVALID_TYPE", "INVALID_LEVEL",
                List.of("Java"), List.of(), List.of()
        );
        when(rawJobRepository.getByIdOrThrow("raw-4")).thenReturn(raw);
        when(rawJobRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(aiExtractor.normalizeJob(any(), any(), any())).thenReturn(badData);
        when(jobRepository.findBySourceAndSourceJobId(any(), any())).thenReturn(Optional.empty());
        when(jobRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        service.normalize("raw-4");

        ArgumentCaptor<Job> jobCaptor = ArgumentCaptor.forClass(Job.class);
        verify(jobRepository).save(jobCaptor.capture());
        assertThat(jobCaptor.getValue().getRoleCategory()).isEqualTo(RoleCategory.UNKNOWN);
        assertThat(jobCaptor.getValue().getRemoteType()).isEqualTo(RemoteType.UNKNOWN);
    }
}

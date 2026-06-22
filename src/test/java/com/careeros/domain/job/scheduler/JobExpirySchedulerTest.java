package com.careeros.domain.job.scheduler;

import com.careeros.domain.job.entity.*;
import com.careeros.domain.job.event.JobExpiredEvent;
import com.careeros.domain.job.repository.JobRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.lang.reflect.Field;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class JobExpirySchedulerTest {

    @Mock JobRepository jobRepository;
    @Mock ApplicationEventPublisher eventPublisher;
    @InjectMocks JobExpiryScheduler scheduler;

    private Job buildActiveJob(String id, int missingRuns) {
        Job job = Job.create("raw", JobSource.GREENHOUSE, "src-" + id,
                "https://src.com", "https://apply.com", "Title", "Corp", "desc",
                RoleCategory.BACKEND_ENGINEER, "US",
                RemoteType.REMOTE, EmploymentType.FULL_TIME, ExperienceLevel.MID,
                List.of(), List.of());
        setField(job, "id", id);
        for (int i = 0; i < missingRuns; i++) job.incrementMissingRuns();
        return job;
    }

    @Test
    void expireStaleJobs_thresholdReached_expiresAndPublishesEvent() {
        Job stale = buildActiveJob("job-1", 3);
        when(jobRepository.findByStatus(JobStatus.ACTIVE)).thenReturn(List.of(stale));
        when(jobRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        scheduler.expireStaleJobs();

        assertThat(stale.getStatus()).isEqualTo(JobStatus.EXPIRED);
        ArgumentCaptor<JobExpiredEvent> captor = ArgumentCaptor.forClass(JobExpiredEvent.class);
        verify(eventPublisher).publishEvent(captor.capture());
        assertThat(captor.getValue().jobId()).isEqualTo("job-1");
    }

    @Test
    void expireStaleJobs_belowThreshold_notExpired() {
        Job healthy = buildActiveJob("job-2", 2);
        when(jobRepository.findByStatus(JobStatus.ACTIVE)).thenReturn(List.of(healthy));

        scheduler.expireStaleJobs();

        assertThat(healthy.getStatus()).isEqualTo(JobStatus.ACTIVE);
        verify(eventPublisher, never()).publishEvent(any());
        verify(jobRepository, never()).save(any());
    }

    @Test
    void expireStaleJobs_mixedJobs_onlyExpiresStalOnes() {
        Job stale = buildActiveJob("job-3", 5);
        Job fresh = buildActiveJob("job-4", 1);
        when(jobRepository.findByStatus(JobStatus.ACTIVE)).thenReturn(List.of(stale, fresh));
        when(jobRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        scheduler.expireStaleJobs();

        assertThat(stale.getStatus()).isEqualTo(JobStatus.EXPIRED);
        assertThat(fresh.getStatus()).isEqualTo(JobStatus.ACTIVE);
        verify(jobRepository, times(1)).save(stale);
        verify(eventPublisher, times(1)).publishEvent(any(JobExpiredEvent.class));
    }

    @Test
    void expireStaleJobs_noActiveJobs_doesNothing() {
        when(jobRepository.findByStatus(JobStatus.ACTIVE)).thenReturn(List.of());

        scheduler.expireStaleJobs();

        verify(jobRepository, never()).save(any());
        verify(eventPublisher, never()).publishEvent(any());
    }

    private void setField(Object target, String name, Object value) {
        try {
            Field f = target.getClass().getDeclaredField(name);
            f.setAccessible(true);
            f.set(target, value);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}

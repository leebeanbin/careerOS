package com.careeros.domain.job.scheduler;

import com.careeros.domain.job.entity.Job;
import com.careeros.domain.job.entity.JobStatus;
import com.careeros.domain.job.event.JobExpiredEvent;
import com.careeros.domain.job.repository.JobRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@ConditionalOnProperty(name = "app.collector.scheduler.enabled", havingValue = "true", matchIfMissing = true)
@RequiredArgsConstructor
@Slf4j
public class JobExpiryScheduler {

    private static final int MISSING_RUNS_THRESHOLD = 3;

    private final JobRepository jobRepository;
    private final ApplicationEventPublisher eventPublisher;

    @Scheduled(cron = "0 0 3 * * *")
    public void expireStaleJobs() {
        List<Job> activeJobs = jobRepository.findByStatus(JobStatus.ACTIVE);
        int expired = 0;

        for (Job job : activeJobs) {
            if (job.getConsecutiveMissingRuns() >= MISSING_RUNS_THRESHOLD) {
                job.expire();
                jobRepository.save(job);
                eventPublisher.publishEvent(new JobExpiredEvent(job.getId(), job.getSource().name()));
                expired++;
            }
        }

        log.info("Job expiry cleanup: {} jobs expired out of {} active", expired, activeJobs.size());
    }
}

package com.careeros.domain.match.scheduler;

import com.careeros.domain.job.entity.Job;
import com.careeros.domain.job.entity.JobStatus;
import com.careeros.domain.job.repository.JobRepository;
import com.careeros.domain.match.repository.MatchRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@ConditionalOnProperty(name = "app.collector.scheduler.enabled", havingValue = "true", matchIfMissing = true)
@RequiredArgsConstructor
@Slf4j
public class MatchCleanupScheduler {

    private final JobRepository jobRepository;
    private final MatchRepository matchRepository;

    @Scheduled(cron = "0 30 3 * * *")
    public void removeMatchesForExpiredJobs() {
        List<Job> expiredJobs = jobRepository.findByStatus(JobStatus.EXPIRED);
        int removed = 0;

        for (Job job : expiredJobs) {
            try {
                matchRepository.deleteByJobId(job.getId());
                removed++;
            } catch (Exception e) {
                log.warn("Failed to delete matches for expired jobId={}: {}", job.getId(), e.getMessage());
            }
        }

        log.info("Match cleanup: removed matches for {}/{} expired jobs", removed, expiredJobs.size());
    }
}

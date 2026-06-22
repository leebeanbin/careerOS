package com.careeros.domain.advisor.scheduler;

import com.careeros.domain.advisor.service.AdvisorService;
import com.careeros.domain.candidate.repository.CandidateGraphRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Triggers AI advisor report generation for all users with a READY candidate graph.
 * Default schedule: every Monday at 09:00 KST (= 00:00 UTC Monday).
 * Override via app.advisor.scheduler.weekly-cron.
 */
@Component
@ConditionalOnProperty(name = "app.advisor.scheduler.enabled", havingValue = "true", matchIfMissing = true)
@RequiredArgsConstructor
@Slf4j
public class WeeklyReportScheduler {

    private final AdvisorService advisorService;
    private final CandidateGraphRepository candidateGraphRepository;

    @Scheduled(cron = "${app.advisor.scheduler.weekly-cron:0 0 0 * * MON}")
    public void runWeeklyReports() {
        List<Long> userIds = candidateGraphRepository.findAllReadyUserIds();
        log.info("Weekly report scheduler triggered: {} eligible users", userIds.size());

        int success = 0;
        int failed = 0;
        for (Long userId : userIds) {
            try {
                advisorService.triggerReport(userId, "WEEKLY");
                success++;
            } catch (Exception e) {
                log.error("Failed to trigger weekly report for userId={}: {}", userId, e.getMessage());
                failed++;
            }
        }
        log.info("Weekly report scheduler done: success={} failed={}", success, failed);
    }
}

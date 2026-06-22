package com.careeros.domain.digest.scheduler;

import com.careeros.domain.digest.service.DailyDigestAgent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.digest.scheduler.enabled", havingValue = "true")
@RequiredArgsConstructor
@Slf4j
public class DailyDigestScheduler {

    private final DailyDigestAgent dailyDigestAgent;

    @Scheduled(cron = "${app.digest.scheduler.cron:0 0 8 * * *}")
    public void runDailyDigest() {
        log.info("[digest] scheduler triggered");
        try {
            dailyDigestAgent.runDailyDigest();
        } catch (Exception e) {
            log.error("[digest] scheduler failed: {}", e.getMessage(), e);
        }
    }
}

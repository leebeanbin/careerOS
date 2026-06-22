package com.careeros.domain.collector.scheduler;

import com.careeros.domain.collector.service.JobCollectionService;
import com.careeros.domain.job.entity.JobSource;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.collector.scheduler.enabled", havingValue = "true", matchIfMissing = true)
public class JobCollectionScheduler {

    private final JobCollectionService jobCollectionService;

    @Scheduled(cron = "${app.collector.scheduler.greenhouse-cron:0 */30 * * * *}")
    public void collectGreenhouse() {
        log.info("Starting scheduled Greenhouse collection");
        jobCollectionService.runCollection(List.of(JobSource.GREENHOUSE), false);
    }

    @Scheduled(cron = "${app.collector.scheduler.lever-cron:0 */30 * * * *}")
    public void collectLever() {
        log.info("Starting scheduled Lever collection");
        jobCollectionService.runCollection(List.of(JobSource.LEVER), false);
    }

    @Scheduled(cron = "${app.collector.scheduler.saramin-cron:0 */60 * * * *}")
    public void collectSaramin() {
        log.info("Starting scheduled Saramin collection");
        jobCollectionService.runCollection(List.of(JobSource.SARAMIN), false);
    }
}

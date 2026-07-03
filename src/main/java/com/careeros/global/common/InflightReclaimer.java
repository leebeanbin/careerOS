package com.careeros.global.common;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * On boot, requeues crash-orphaned in-flight messages for every worker queue.
 * Runs under the same flag as the workers — if they are off (tests), nothing
 * would consume the reclaimed messages anyway.
 */
@Component
@ConditionalOnProperty(name = "app.worker.enabled", havingValue = "true", matchIfMissing = true)
@RequiredArgsConstructor
@Slf4j
public class InflightReclaimer {

    private final RedisQueueConsumer redisQueueConsumer;

    @Value("${app.queue.resume-analysis}") private String resumeQueue;
    @Value("${app.queue.job-normalization}") private String jobQueue;
    @Value("${app.queue.github-sync}") private String githubQueue;
    @Value("${app.queue.match-recalculation}") private String matchQueue;
    @Value("${app.queue.advisor-report}") private String advisorQueue;

    @EventListener(ApplicationReadyEvent.class)
    public void reclaimAll() {
        for (String queue : List.of(resumeQueue, jobQueue, githubQueue, matchQueue, advisorQueue)) {
            try {
                int n = redisQueueConsumer.reclaimInflight(queue);
                if (n > 0) log.warn("Reclaimed {} crash-orphaned inflight message(s) → {}", n, queue);
            } catch (Exception e) {
                log.error("Inflight reclaim failed for {}: {}", queue, e.getMessage());
            }
        }
    }
}

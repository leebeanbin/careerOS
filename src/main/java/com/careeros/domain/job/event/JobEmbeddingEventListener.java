package com.careeros.domain.job.event;

import com.careeros.domain.job.service.JobEmbeddingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@RequiredArgsConstructor
@Slf4j
public class JobEmbeddingEventListener {

    private final JobEmbeddingService jobEmbeddingService;

    // fallbackExecution: the publisher is a Mongo-only service with no active tx —
    // without it this AFTER_COMMIT listener is silently skipped (event lost)
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    @Async("eventExecutor")
    public void onJobNormalized(JobNormalizedEvent event) {
        try {
            jobEmbeddingService.generateAndStore(event.jobId());
        } catch (Exception e) {
            log.error("Embedding generation failed after commit: jobId={}", event.jobId(), e);
        }
    }
}

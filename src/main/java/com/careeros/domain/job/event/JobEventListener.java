package com.careeros.domain.job.event;

import com.careeros.global.common.RedisQueueConsumer;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@RequiredArgsConstructor
@Slf4j
public class JobEventListener {

    private final RedisQueueConsumer redisQueueConsumer;
    private final ObjectMapper objectMapper;

    @Value("${app.queue.job-normalization}")
    private String normalizationQueueKey;

    // fallbackExecution: the publisher is a Mongo-only service with no active tx —
    // without it this AFTER_COMMIT listener is silently skipped (event lost)
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    @Async("eventExecutor")
    public void onRawJobCollected(RawJobCollectedEvent event) {
        try {
            record NormalizationMessage(String rawJobId, String source) {}
            String payload = objectMapper.writeValueAsString(new NormalizationMessage(event.rawJobId(), event.source()));
            redisQueueConsumer.enqueue(normalizationQueueKey, payload);
            log.debug("Enqueued job normalization: rawJobId={}", event.rawJobId());
        } catch (JsonProcessingException e) {
            log.error("Failed to enqueue job normalization: rawJobId={}", event.rawJobId(), e);
        }
    }
}

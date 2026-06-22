package com.careeros.domain.resume.event;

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
public class ResumeEventListener {

    private final RedisQueueConsumer redisQueueConsumer;
    private final ObjectMapper objectMapper;

    @Value("${app.queue.resume-analysis}")
    private String queueKey;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async("eventExecutor")
    public void onResumeUploaded(ResumeUploadedEvent event) {
        try {
            var message = new ResumeAnalysisMessage(event.traceId(), event.userId(), event.resumeId());
            redisQueueConsumer.enqueue(queueKey, objectMapper.writeValueAsString(message));
            log.debug("Enqueued resume analysis: resumeId={}", event.resumeId());
        } catch (JsonProcessingException e) {
            log.error("Failed to enqueue resume analysis: resumeId={}", event.resumeId(), e);
        }
    }

    record ResumeAnalysisMessage(String traceId, Long userId, String resumeId) {}
}

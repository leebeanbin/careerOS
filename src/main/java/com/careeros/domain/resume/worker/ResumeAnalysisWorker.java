package com.careeros.domain.resume.worker;

import com.careeros.domain.resume.service.ResumeAnalysisService;
import com.careeros.global.common.RedisQueueConsumer;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.collector.scheduler.enabled", havingValue = "true", matchIfMissing = true)
@RequiredArgsConstructor
@Slf4j
public class ResumeAnalysisWorker {

    private final RedisQueueConsumer redisQueueConsumer;
    private final ResumeAnalysisService resumeAnalysisService;
    private final ObjectMapper objectMapper;

    @Value("${app.queue.resume-analysis}")
    private String queueKey;

    @Scheduled(fixedDelay = 1000)
    public void process() {
        String raw = redisQueueConsumer.poll(queueKey);
        if (raw == null) return;

        try {
            Message msg = objectMapper.readValue(raw, Message.class);
            if (msg.traceId() != null) MDC.put("traceId", msg.traceId());
            MDC.put("userId", String.valueOf(msg.userId()));
            resumeAnalysisService.analyze(msg.userId(), msg.resumeId());
            redisQueueConsumer.ack(queueKey, raw);
        } catch (JsonProcessingException e) {
            log.error("Failed to deserialize resume analysis message: {}", raw, e);
            redisQueueConsumer.nack(queueKey, raw);
        } catch (Exception e) {
            log.error("Resume analysis worker error", e);
            redisQueueConsumer.nack(queueKey, raw);
        } finally {
            MDC.remove("traceId");
            MDC.remove("userId");
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Message(String traceId, Long userId, String resumeId) {}
}

package com.careeros.domain.advisor.worker;

import org.slf4j.MDC;
import com.careeros.domain.advisor.service.AdvisorService;
import com.careeros.global.common.RedisQueueConsumer;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.worker.enabled", havingValue = "true", matchIfMissing = true)
@RequiredArgsConstructor
@Slf4j
public class AdvisorReportWorker {

    private final RedisQueueConsumer redisQueueConsumer;
    private final AdvisorService advisorService;
    private final ObjectMapper objectMapper;

    @Value("${app.queue.advisor-report}")
    private String queueKey;

    @Scheduled(fixedDelay = 2000)
    public void process() {
        String raw = redisQueueConsumer.poll(queueKey);
        if (raw == null) return;

        try {
            Message msg = objectMapper.readValue(raw, Message.class);
            MDC.put("userId", String.valueOf(msg.userId()));
            log.debug("Generating advisor report: reportId={} userId={}", msg.reportId(), msg.userId());
            advisorService.generateReport(msg.reportId(), msg.userId(), msg.reason());
            redisQueueConsumer.ack(queueKey, raw);
        } catch (JsonProcessingException e) {
            log.error("Failed to deserialize advisor report message: {}", raw, e);
            redisQueueConsumer.nack(queueKey, raw);
        } catch (Exception e) {
            log.error("Advisor report worker error: {}", e.getMessage(), e);
            redisQueueConsumer.nack(queueKey, raw);
        } finally {
            MDC.remove("userId");
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Message(String reportId, Long userId, String reason) {}
}

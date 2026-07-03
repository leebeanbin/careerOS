package com.careeros.domain.match.worker;

import org.slf4j.MDC;
import com.careeros.domain.match.service.MatchService;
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
public class MatchRecalculationWorker {

    private final RedisQueueConsumer redisQueueConsumer;
    private final MatchService matchService;
    private final ObjectMapper objectMapper;

    @Value("${app.queue.match-recalculation}")
    private String queueKey;

    @Scheduled(fixedDelay = 2000)
    public void process() {
        // drain up to a bounded batch per tick — graph rebuilds enqueue bursts of
        // per-job messages, and 1 msg/2s made backlogs take O(n*2s) to clear
        for (int i = 0; i < 50; i++) {
            if (!processOne()) return;
        }
    }

    private boolean processOne() {
        String raw = redisQueueConsumer.poll(queueKey);
        if (raw == null) return false;

        try {
            Message msg = objectMapper.readValue(raw, Message.class);
            MDC.put("userId", String.valueOf(msg.userId()));

            if (msg.jobId() != null) {
                matchService.calculateMatch(msg.userId(), msg.jobId());
            } else {
                // ponytail: guard against unbounded ACTIVE job scan; enqueue per-job messages instead
                log.warn("Skipping unbounded match recalculation for userId={} — jobId must be specified", msg.userId());
            }
            redisQueueConsumer.ack(queueKey, raw);
        } catch (JsonProcessingException e) {
            log.error("Failed to deserialize match recalculation message: {}", raw, e);
            redisQueueConsumer.nack(queueKey, raw);
        } catch (Exception e) {
            log.error("Match recalculation worker error: {}", e.getMessage(), e);
            redisQueueConsumer.nack(queueKey, raw);
        } finally {
            MDC.remove("userId");
        }
        return true;
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Message(Long userId, String jobId, String reason) {}
}

package com.careeros.domain.github.worker;

import com.careeros.domain.github.service.GithubAnalysisService;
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
public class GithubSyncWorker {

    private final RedisQueueConsumer redisQueueConsumer;
    private final GithubAnalysisService githubAnalysisService;
    private final ObjectMapper objectMapper;

    @Value("${app.queue.github-sync}")
    private String queueKey;

    @Scheduled(fixedDelay = 1000)
    public void process() {
        String raw = redisQueueConsumer.poll(queueKey);
        if (raw == null) return;

        try {
            Message msg = objectMapper.readValue(raw, Message.class);
            MDC.put("userId", String.valueOf(msg.userId()));
            githubAnalysisService.runSync(msg.userId(), msg.syncId(), msg.force());
            redisQueueConsumer.ack(queueKey, raw);
        } catch (JsonProcessingException e) {
            log.error("Failed to deserialize github sync message: {}", raw, e);
            redisQueueConsumer.nack(queueKey, raw);
        } catch (Exception e) {
            log.error("GitHub sync worker error", e);
            redisQueueConsumer.nack(queueKey, raw);
        } finally {
            MDC.remove("userId");
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Message(Long userId, String syncId, boolean force) {}
}

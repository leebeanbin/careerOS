package com.careeros.domain.job.worker;

import com.careeros.domain.job.service.JobNormalizationService;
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
@ConditionalOnProperty(name = "app.collector.scheduler.enabled", havingValue = "true", matchIfMissing = true)
@RequiredArgsConstructor
@Slf4j
public class JobNormalizationWorker {

    private final RedisQueueConsumer redisQueueConsumer;
    private final JobNormalizationService jobNormalizationService;
    private final ObjectMapper objectMapper;

    @Value("${app.queue.job-normalization}")
    private String queueKey;

    @Scheduled(fixedDelay = 1000)
    public void process() {
        String raw = redisQueueConsumer.poll(queueKey);
        if (raw == null) return;

        try {
            Message msg = objectMapper.readValue(raw, Message.class);
            log.debug("Processing job normalization: rawJobId={}", msg.rawJobId());
            jobNormalizationService.normalize(msg.rawJobId());
            redisQueueConsumer.ack(queueKey, raw);
        } catch (JsonProcessingException e) {
            log.error("Failed to deserialize normalization message: {}", raw, e);
            redisQueueConsumer.nack(queueKey, raw);
        } catch (Exception e) {
            log.error("Job normalization worker error for message: {}", raw, e);
            redisQueueConsumer.nack(queueKey, raw);
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Message(String rawJobId, String source) {}
}

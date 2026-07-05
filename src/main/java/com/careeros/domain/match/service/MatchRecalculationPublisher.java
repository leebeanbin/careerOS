package com.careeros.domain.match.service;

import com.careeros.global.common.RedisQueueConsumer;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Single place that writes to queue:match-recalculation — shared by MatchEventListener
 * (per-match recalculation) and MatchDiscoveryService (bulk first-time discovery), so the
 * message shape only exists once instead of two independently-defined record copies.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class MatchRecalculationPublisher {

    private final RedisQueueConsumer redisQueueConsumer;
    private final ObjectMapper objectMapper;

    @Value("${app.queue.match-recalculation}")
    private String matchQueueKey;

    public void enqueue(Long userId, String jobId, String reason) {
        try {
            String payload = objectMapper.writeValueAsString(new Message(userId, jobId, reason));
            redisQueueConsumer.enqueue(matchQueueKey, payload);
        } catch (JsonProcessingException e) {
            log.error("Failed to enqueue match recalculation: userId={} jobId={}", userId, jobId, e);
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Message(Long userId, String jobId, String reason) {}
}

package com.careeros.global.common;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class RedisQueueConsumer {

    private static final String IN_FLIGHT_SUFFIX = ":inflight";
    private static final String DLQ_SUFFIX = ":dlq";

    private final StringRedisTemplate redisTemplate;

    public void enqueue(String queueKey, String payload) {
        redisTemplate.opsForList().leftPush(queueKey, payload);
    }

    // TODO [P2]: messages stuck in :inflight after a crash between poll() and ack()
    //  are never redelivered — the list has no timestamps, so a reaper needs a
    //  ZSET (payload → polledAt) or per-message lease keys to detect staleness.

    // RPOPLPUSH — atomically move message to in-flight list while processing
    public String poll(String queueKey) {
        return redisTemplate.opsForList().rightPopAndLeftPush(queueKey, queueKey + IN_FLIGHT_SUFFIX);
    }

    public void ack(String queueKey, String payload) {
        redisTemplate.opsForList().remove(queueKey + IN_FLIGHT_SUFFIX, 1, payload);
    }

    public void nack(String queueKey, String payload) {
        redisTemplate.opsForList().remove(queueKey + IN_FLIGHT_SUFFIX, 1, payload);
        redisTemplate.opsForList().leftPush(queueKey + DLQ_SUFFIX, payload);
    }
}

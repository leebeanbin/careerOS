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

    /**
     * Requeue everything left in :inflight back onto the main queue.
     * Single-worker-instance assumption (this monolith): at startup, any
     * inflight entry is an orphan from a crash between poll() and ack() —
     * no timestamps or lease keys needed to know it's stale.
     */
    public int reclaimInflight(String queueKey) {
        int reclaimed = 0;
        // bounded: a poisoned loop can't spin forever if assumptions break
        while (reclaimed < 10_000) {
            String payload = redisTemplate.opsForList()
                    .rightPopAndLeftPush(queueKey + IN_FLIGHT_SUFFIX, queueKey);
            if (payload == null) break;
            reclaimed++;
        }
        return reclaimed;
    }
}

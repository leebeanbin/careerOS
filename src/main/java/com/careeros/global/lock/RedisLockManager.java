package com.careeros.global.lock;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Component
@RequiredArgsConstructor
@Slf4j
public class RedisLockManager implements LockManager {

    private final StringRedisTemplate redisTemplate;

    @Override
    public boolean acquire(String key, String value, long waitTimeMs, long leaseTimeMs) {
        long deadline = System.currentTimeMillis() + waitTimeMs;
        while (System.currentTimeMillis() < deadline) {
            Boolean set = redisTemplate.opsForValue()
                    .setIfAbsent(key, value, Duration.ofMillis(leaseTimeMs));
            if (Boolean.TRUE.equals(set)) return true;
            try {
                Thread.sleep(50);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return false;
            }
        }
        return false;
    }

    @Override
    public void release(String key, String value) {
        String stored = redisTemplate.opsForValue().get(key);
        if (value.equals(stored)) {
            redisTemplate.delete(key);
        }
    }
}

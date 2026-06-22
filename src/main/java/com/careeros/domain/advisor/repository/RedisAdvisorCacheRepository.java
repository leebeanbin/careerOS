package com.careeros.domain.advisor.repository;

import com.careeros.domain.advisor.dto.AdvisorDto;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Repository;

import java.time.Duration;
import java.util.Optional;

@Slf4j
@Repository
@RequiredArgsConstructor
public class RedisAdvisorCacheRepository {

    private static final String KEY_PREFIX = "advisor:user:%d:dashboard";
    private static final Duration TTL = Duration.ofHours(1);

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    public Optional<AdvisorDto.DashboardResponse> find(Long userId) {
        String key = key(userId);
        String json = redisTemplate.opsForValue().get(key);
        if (json == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(objectMapper.readValue(json, AdvisorDto.DashboardResponse.class));
        } catch (Exception e) {
            log.warn("Failed to deserialize advisor cache: userId={} - {}", userId, e.getMessage());
            redisTemplate.delete(key);
            return Optional.empty();
        }
    }

    public void put(Long userId, AdvisorDto.DashboardResponse response) {
        try {
            redisTemplate.opsForValue().set(key(userId), objectMapper.writeValueAsString(response), TTL);
        } catch (Exception e) {
            log.warn("Failed to serialize advisor cache: userId={} - {}", userId, e.getMessage());
        }
    }

    public void invalidate(Long userId) {
        Boolean deleted = redisTemplate.delete(key(userId));
        log.debug("Advisor cache invalidated: userId={} deleted={}", userId, deleted);
    }

    private String key(Long userId) {
        return String.format(KEY_PREFIX, userId);
    }
}

package com.careeros.domain.match.repository;

import com.careeros.domain.match.dto.MatchDto;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Repository;

import java.time.Duration;
import java.util.List;
import java.util.Optional;

/**
 * Redis-backed cache for top match results per user.
 *
 * Key pattern : match:user:{userId}:top
 * TTL         : 30 minutes
 *
 * Invalidation: MatchEventListener calls {@code invalidate(userId)} on
 * {@code MatchCalculatedEvent} (AFTER_COMMIT). This triggers the
 * MatchRecalculationWorker to recalculate via {@code queue:match-recalculation}.
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class RedisMatchCacheRepository {

    private static final String KEY_PREFIX = "match:user:%d:top";
    private static final Duration TTL = Duration.ofMinutes(30);

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    // ----- Read -----

    public Optional<List<MatchDto.ListItem>> findTop(Long userId) {
        String key = key(userId);
        String json = redisTemplate.opsForValue().get(key);
        if (json == null) {
            return Optional.empty();
        }
        try {
            List<MatchDto.ListItem> items = objectMapper.readValue(
                    json, new TypeReference<>() {});
            return Optional.of(items);
        } catch (Exception e) {
            log.warn("Failed to deserialize match cache: userId={} - {}", userId, e.getMessage());
            redisTemplate.delete(key);   // corrupt cache → evict
            return Optional.empty();
        }
    }

    // ----- Write -----

    public void putTop(Long userId, List<MatchDto.ListItem> items) {
        try {
            String json = objectMapper.writeValueAsString(items);
            redisTemplate.opsForValue().set(key(userId), json, TTL);
        } catch (Exception e) {
            log.warn("Failed to serialize match cache: userId={} - {}", userId, e.getMessage());
        }
    }

    // ----- Invalidate -----

    public void invalidate(Long userId) {
        Boolean deleted = redisTemplate.delete(key(userId));
        log.debug("Match cache invalidated: userId={} deleted={}", userId, deleted);
    }

    // ----- Util -----

    private String key(Long userId) {
        return String.format(KEY_PREFIX, userId);
    }
}

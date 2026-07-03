package com.careeros.global.security;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Repository;

import java.time.Duration;
import java.util.List;

@Repository
@RequiredArgsConstructor
public class RedisTokenRepository {

    private static final String ACCESS_TOKEN_KEY = "auth:access:%d";
    private static final String REFRESH_TOKEN_KEY = "auth:refresh:%d";

    @Value("${app.jwt.access-token-expiry:3600}")
    private long accessTokenExpirySeconds;

    @Value("${app.jwt.refresh-token-expiry:604800}")
    private long refreshTokenExpirySeconds;

    // reverse lookup: refreshToken value → userId (same TTL as refresh token)
    private static final String REFRESH_LOOKUP_KEY = "auth:refresh-lookup:%s";

    private final StringRedisTemplate redisTemplate;

    public void saveAccessToken(Long userId, String token) {
        redisTemplate.opsForValue().set(
                String.format(ACCESS_TOKEN_KEY, userId),
                token,
                Duration.ofSeconds(accessTokenExpirySeconds)
        );
    }

    public boolean isAccessTokenValid(Long userId, String token) {
        String stored = redisTemplate.opsForValue().get(String.format(ACCESS_TOKEN_KEY, userId));
        return token.equals(stored);
    }

    public void deleteAccessToken(Long userId) {
        redisTemplate.delete(String.format(ACCESS_TOKEN_KEY, userId));
    }

    public void saveRefreshToken(Long userId, String refreshToken) {
        Duration ttl = Duration.ofSeconds(refreshTokenExpirySeconds);
        redisTemplate.opsForValue().set(String.format(REFRESH_TOKEN_KEY, userId), refreshToken, ttl);
        redisTemplate.opsForValue().set(String.format(REFRESH_LOOKUP_KEY, refreshToken), String.valueOf(userId), ttl);
    }

    public Long findUserIdByRefreshToken(String refreshToken) {
        String value = redisTemplate.opsForValue().get(String.format(REFRESH_LOOKUP_KEY, refreshToken));
        if (value == null) return null;
        return Long.parseLong(value);
    }

    public boolean isRefreshTokenValid(Long userId, String refreshToken) {
        String stored = redisTemplate.opsForValue().get(String.format(REFRESH_TOKEN_KEY, userId));
        return refreshToken.equals(stored);
    }

    /** Atomic check-and-rotate: compare the stored token and swap to the new one
     *  in a single Lua script. Exactly one of N concurrent reissue calls with the
     *  same old token wins; losers (races or replayed stolen tokens) get false. */
    private static final DefaultRedisScript<Long> ROTATE_SCRIPT = new DefaultRedisScript<>("""
            local stored = redis.call('GET', KEYS[1])
            if stored ~= ARGV[1] then return 0 end
            redis.call('DEL', KEYS[2])
            redis.call('SET', KEYS[1], ARGV[2], 'EX', ARGV[3])
            redis.call('SET', KEYS[3], ARGV[4], 'EX', ARGV[3])
            return 1
            """, Long.class);

    public boolean rotateRefreshToken(Long userId, String oldToken, String newToken) {
        Long result = redisTemplate.execute(ROTATE_SCRIPT,
                List.of(String.format(REFRESH_TOKEN_KEY, userId),
                        String.format(REFRESH_LOOKUP_KEY, oldToken),
                        String.format(REFRESH_LOOKUP_KEY, newToken)),
                oldToken, newToken, String.valueOf(refreshTokenExpirySeconds), String.valueOf(userId));
        return result != null && result == 1L;
    }

    public void deleteRefreshToken(Long userId) {
        String token = redisTemplate.opsForValue().get(String.format(REFRESH_TOKEN_KEY, userId));
        redisTemplate.delete(String.format(REFRESH_TOKEN_KEY, userId));
        if (token != null) {
            redisTemplate.delete(String.format(REFRESH_LOOKUP_KEY, token));
        }
    }

    public void deleteAll(Long userId) {
        String token = redisTemplate.opsForValue().get(String.format(REFRESH_TOKEN_KEY, userId));
        redisTemplate.delete(String.format(ACCESS_TOKEN_KEY, userId));
        redisTemplate.delete(String.format(REFRESH_TOKEN_KEY, userId));
        if (token != null) {
            redisTemplate.delete(String.format(REFRESH_LOOKUP_KEY, token));
        }
    }
}

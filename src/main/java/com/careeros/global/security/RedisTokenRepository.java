package com.careeros.global.security;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Repository;

import java.time.Duration;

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

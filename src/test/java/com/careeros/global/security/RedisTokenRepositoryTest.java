package com.careeros.global.security;

import com.careeros.BaseIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

class RedisTokenRepositoryTest extends BaseIntegrationTest {

    @Autowired RedisTokenRepository tokenRepository;

    @Test
    void rotateRefreshToken_validOldToken_swapsTokenAndLookup() {
        tokenRepository.saveRefreshToken(900L, "old-token");

        boolean rotated = tokenRepository.rotateRefreshToken(900L, "old-token", "new-token");

        assertThat(rotated).isTrue();
        assertThat(tokenRepository.isRefreshTokenValid(900L, "new-token")).isTrue();
        assertThat(tokenRepository.findUserIdByRefreshToken("old-token")).isNull();
        assertThat(tokenRepository.findUserIdByRefreshToken("new-token")).isEqualTo(900L);
    }

    @Test
    void rotateRefreshToken_staleOldToken_fails() {
        tokenRepository.saveRefreshToken(901L, "current");

        assertThat(tokenRepository.rotateRefreshToken(901L, "stolen-or-stale", "attacker")).isFalse();
        assertThat(tokenRepository.isRefreshTokenValid(901L, "current")).isTrue();
        assertThat(tokenRepository.findUserIdByRefreshToken("attacker")).isNull();
    }

    @Test
    void rotateRefreshToken_concurrentSameToken_exactlyOneWins() throws Exception {
        tokenRepository.saveRefreshToken(902L, "shared-old");
        int threads = 8;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<Boolean>> results = new java.util.ArrayList<>();
            for (int i = 0; i < threads; i++) {
                String candidate = "new-" + i;
                results.add(pool.submit(() -> {
                    start.await();
                    return tokenRepository.rotateRefreshToken(902L, "shared-old", candidate);
                }));
            }
            start.countDown();

            long winners = 0;
            for (Future<Boolean> r : results) {
                if (r.get()) winners++;
            }
            assertThat(winners).isEqualTo(1);
        } finally {
            pool.shutdownNow();
        }
    }
}

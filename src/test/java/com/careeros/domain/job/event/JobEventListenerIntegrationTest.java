package com.careeros.domain.job.event;

import com.careeros.BaseIntegrationTest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.redis.core.StringRedisTemplate;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Regression guard for the silent event-loss class of bug: publishers without an
 * active transaction (Mongo-only services) must still reach AFTER_COMMIT listeners
 * via fallbackExecution — without it the collection→normalization pipeline is dead.
 */
class JobEventListenerIntegrationTest extends BaseIntegrationTest {

    @Autowired ApplicationEventPublisher eventPublisher;
    @Autowired StringRedisTemplate redisTemplate;

    @Value("${app.queue.job-normalization}")
    String normalizationQueueKey;

    @AfterEach
    void cleanUp() {
        redisTemplate.delete(normalizationQueueKey);
    }

    @Test
    void rawJobCollected_publishedWithoutTransaction_stillEnqueuesNormalization() throws Exception {
        // deliberately published OUTSIDE any @Transactional scope
        eventPublisher.publishEvent(new RawJobCollectedEvent("raw-evt-1", "GREENHOUSE"));

        // listener runs on the async eventExecutor — poll briefly
        Long size = 0L;
        for (int i = 0; i < 50 && (size == null || size == 0); i++) {
            Thread.sleep(100);
            size = redisTemplate.opsForList().size(normalizationQueueKey);
        }
        assertThat(size).isEqualTo(1L);
        assertThat(redisTemplate.opsForList().rightPop(normalizationQueueKey)).contains("raw-evt-1");
    }
}

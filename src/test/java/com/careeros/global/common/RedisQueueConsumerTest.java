package com.careeros.global.common;

import com.careeros.BaseIntegrationTest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;

import static org.assertj.core.api.Assertions.assertThat;

class RedisQueueConsumerTest extends BaseIntegrationTest {

    private static final String QUEUE = "queue:test-consumer";

    @Autowired RedisQueueConsumer consumer;
    @Autowired StringRedisTemplate redisTemplate;

    @AfterEach
    void cleanUp() {
        redisTemplate.delete(QUEUE);
        redisTemplate.delete(QUEUE + ":inflight");
        redisTemplate.delete(QUEUE + ":dlq");
    }

    @Test
    void poll_movesMessageToInflight_ackRemovesIt() {
        consumer.enqueue(QUEUE, "msg-1");

        String polled = consumer.poll(QUEUE);

        assertThat(polled).isEqualTo("msg-1");
        assertThat(redisTemplate.opsForList().size(QUEUE)).isZero();
        assertThat(redisTemplate.opsForList().size(QUEUE + ":inflight")).isEqualTo(1);

        consumer.ack(QUEUE, polled);
        assertThat(redisTemplate.opsForList().size(QUEUE + ":inflight")).isZero();
    }

    @Test
    void nack_movesMessageToDlq_notBackToQueue() {
        consumer.enqueue(QUEUE, "poison");
        String polled = consumer.poll(QUEUE);

        consumer.nack(QUEUE, polled);

        assertThat(redisTemplate.opsForList().size(QUEUE)).isZero();
        assertThat(redisTemplate.opsForList().size(QUEUE + ":inflight")).isZero();
        assertThat(redisTemplate.opsForList().rightPop(QUEUE + ":dlq")).isEqualTo("poison");
    }

    @Test
    void reclaimInflight_movesOrphansBackToQueue() {
        consumer.enqueue(QUEUE, "orphan-1");
        consumer.enqueue(QUEUE, "orphan-2");
        consumer.poll(QUEUE);
        consumer.poll(QUEUE);
        // crash simulation: neither ack nor nack — both sit in :inflight

        int reclaimed = consumer.reclaimInflight(QUEUE);

        assertThat(reclaimed).isEqualTo(2);
        assertThat(redisTemplate.opsForList().size(QUEUE + ":inflight")).isZero();
        assertThat(redisTemplate.opsForList().size(QUEUE)).isEqualTo(2);
        // reclaimed messages are pollable again
        assertThat(consumer.poll(QUEUE)).isNotNull();
    }

    @Test
    void poll_fifoOrdering_preserved() {
        consumer.enqueue(QUEUE, "first");
        consumer.enqueue(QUEUE, "second");

        assertThat(consumer.poll(QUEUE)).isEqualTo("first");
        assertThat(consumer.poll(QUEUE)).isEqualTo("second");
        assertThat(consumer.poll(QUEUE)).isNull();
    }
}

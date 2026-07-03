package com.careeros.domain.match.worker;

import com.careeros.domain.match.service.MatchService;
import com.careeros.global.common.RedisQueueConsumer;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MatchRecalculationWorkerTest {

    @Mock RedisQueueConsumer redisQueueConsumer;
    @Mock MatchService matchService;
    @Spy ObjectMapper objectMapper;
    @InjectMocks MatchRecalculationWorker worker;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(worker, "queueKey", "queue:match-recalculation");
    }

    @Test
    void process_nullMessage_skips() {
        when(redisQueueConsumer.poll("queue:match-recalculation")).thenReturn(null);

        worker.process();

        verifyNoInteractions(matchService);
    }

    @Test
    void process_validMessageWithJobId_calculatesAndAcks() {
        String raw = "{\"userId\":1,\"jobId\":\"job-1\",\"reason\":\"GRAPH_UPDATED\"}";
        when(redisQueueConsumer.poll("queue:match-recalculation")).thenReturn(raw).thenReturn(null);

        worker.process();

        verify(matchService).calculateMatch(1L, "job-1");
        verify(redisQueueConsumer).ack("queue:match-recalculation", raw);
    }

    @Test
    void process_nullJobId_acksWithoutCalculating() {
        String raw = "{\"userId\":1,\"jobId\":null,\"reason\":\"GRAPH_UPDATED\"}";
        when(redisQueueConsumer.poll("queue:match-recalculation")).thenReturn(raw).thenReturn(null);

        worker.process();

        verifyNoInteractions(matchService);
        verify(redisQueueConsumer).ack("queue:match-recalculation", raw);
    }

    @Test
    void process_invalidJson_nacks() {
        String raw = "not-json";
        when(redisQueueConsumer.poll("queue:match-recalculation")).thenReturn(raw).thenReturn(null);

        worker.process();

        verifyNoInteractions(matchService);
        verify(redisQueueConsumer).nack("queue:match-recalculation", raw);
        verify(redisQueueConsumer, never()).ack(any(), any());
    }

    @Test
    void process_serviceThrows_nacks() {
        String raw = "{\"userId\":1,\"jobId\":\"job-1\",\"reason\":\"GRAPH_UPDATED\"}";
        when(redisQueueConsumer.poll("queue:match-recalculation")).thenReturn(raw).thenReturn(null);
        doThrow(new RuntimeException("lock timeout")).when(matchService).calculateMatch(anyLong(), anyString());

        worker.process();

        verify(redisQueueConsumer).nack("queue:match-recalculation", raw);
        verify(redisQueueConsumer, never()).ack(any(), any());
    }
}

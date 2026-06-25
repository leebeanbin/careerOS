package com.careeros.domain.github.worker;

import com.careeros.domain.github.service.GithubAnalysisService;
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
class GithubSyncWorkerTest {

    @Mock RedisQueueConsumer redisQueueConsumer;
    @Mock GithubAnalysisService githubAnalysisService;
    @Spy ObjectMapper objectMapper;
    @InjectMocks GithubSyncWorker worker;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(worker, "queueKey", "queue:github-sync");
    }

    @Test
    void process_nullMessage_skips() {
        when(redisQueueConsumer.poll("queue:github-sync")).thenReturn(null);

        worker.process();

        verifyNoInteractions(githubAnalysisService);
    }

    @Test
    void process_validMessage_runsAndAcks() throws Exception {
        String raw = "{\"userId\":1,\"syncId\":\"sync-1\",\"force\":false}";
        when(redisQueueConsumer.poll("queue:github-sync")).thenReturn(raw);

        worker.process();

        verify(githubAnalysisService).runSync(1L, "sync-1", false);
        verify(redisQueueConsumer).ack("queue:github-sync", raw);
        verify(redisQueueConsumer, never()).nack(any(), any());
    }

    @Test
    void process_invalidJson_nacksWithoutCallingService() {
        String raw = "not-json";
        when(redisQueueConsumer.poll("queue:github-sync")).thenReturn(raw);

        worker.process();

        verifyNoInteractions(githubAnalysisService);
        verify(redisQueueConsumer).nack("queue:github-sync", raw);
        verify(redisQueueConsumer, never()).ack(any(), any());
    }

    @Test
    void process_serviceThrows_nacks() throws Exception {
        String raw = "{\"userId\":1,\"syncId\":\"sync-1\",\"force\":true}";
        when(redisQueueConsumer.poll("queue:github-sync")).thenReturn(raw);
        doThrow(new RuntimeException("sync failed")).when(githubAnalysisService)
                .runSync(anyLong(), anyString(), anyBoolean());

        worker.process();

        verify(redisQueueConsumer).nack("queue:github-sync", raw);
        verify(redisQueueConsumer, never()).ack(any(), any());
    }
}

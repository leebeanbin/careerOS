package com.careeros.domain.advisor.worker;

import com.careeros.domain.advisor.service.AdvisorService;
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
class AdvisorReportWorkerTest {

    @Mock RedisQueueConsumer redisQueueConsumer;
    @Mock AdvisorService advisorService;
    @Spy ObjectMapper objectMapper;
    @InjectMocks AdvisorReportWorker worker;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(worker, "queueKey", "queue:advisor-report");
    }

    @Test
    void process_nullMessage_skips() {
        when(redisQueueConsumer.poll("queue:advisor-report")).thenReturn(null);

        worker.process();

        verifyNoInteractions(advisorService);
    }

    @Test
    void process_validMessage_generatesAndAcks() {
        String raw = "{\"reportId\":\"r-1\",\"userId\":1,\"reason\":\"MANUAL\"}";
        when(redisQueueConsumer.poll("queue:advisor-report")).thenReturn(raw);

        worker.process();

        verify(advisorService).generateReport("r-1", 1L, "MANUAL");
        verify(redisQueueConsumer).ack("queue:advisor-report", raw);
        verify(redisQueueConsumer, never()).nack(any(), any());
    }

    @Test
    void process_invalidJson_nacks() {
        String raw = "bad-json";
        when(redisQueueConsumer.poll("queue:advisor-report")).thenReturn(raw);

        worker.process();

        verifyNoInteractions(advisorService);
        verify(redisQueueConsumer).nack("queue:advisor-report", raw);
        verify(redisQueueConsumer, never()).ack(any(), any());
    }

    @Test
    void process_serviceThrows_nacks() {
        String raw = "{\"reportId\":\"r-1\",\"userId\":1,\"reason\":\"MANUAL\"}";
        when(redisQueueConsumer.poll("queue:advisor-report")).thenReturn(raw);
        doThrow(new RuntimeException("AI unavailable")).when(advisorService)
                .generateReport(anyString(), anyLong(), anyString());

        worker.process();

        verify(redisQueueConsumer).nack("queue:advisor-report", raw);
        verify(redisQueueConsumer, never()).ack(any(), any());
    }
}

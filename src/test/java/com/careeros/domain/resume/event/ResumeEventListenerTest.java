package com.careeros.domain.resume.event;

import com.careeros.global.common.RedisQueueConsumer;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ResumeEventListenerTest {

    @Mock RedisQueueConsumer redisQueueConsumer;
    @Mock ObjectMapper objectMapper;
    @InjectMocks ResumeEventListener listener;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(listener, "queueKey", "queue:resume-analysis");
    }

    @Test
    void onResumeUploaded_success_enqueuesToRedis() throws Exception {
        when(objectMapper.writeValueAsString(any())).thenReturn("{\"traceId\":\"t\"}");

        listener.onResumeUploaded(new ResumeUploadedEvent(1L, "r-1", "trace-1"));

        verify(redisQueueConsumer).enqueue(eq("queue:resume-analysis"), anyString());
    }

    @Test
    void onResumeUploaded_serializationFailure_doesNotPropagate() throws Exception {
        when(objectMapper.writeValueAsString(any()))
                .thenThrow(mock(JsonProcessingException.class));

        listener.onResumeUploaded(new ResumeUploadedEvent(1L, "r-1", "trace-1"));

        verifyNoInteractions(redisQueueConsumer);
    }
}

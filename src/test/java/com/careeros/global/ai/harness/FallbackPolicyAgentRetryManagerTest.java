package com.careeros.global.ai.harness;

import com.careeros.global.ai.AiCallException;
import com.careeros.global.ai.AiFallbackPolicy;
import com.careeros.global.ai.AiFailureType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FallbackPolicyAgentRetryManagerTest {

    @Mock AiFallbackPolicy fallbackPolicy;
    @InjectMocks FallbackPolicyAgentRetryManager retryManager;

    @Test
    void executeWithRetry_noException_returnsContext() {
        AgentContext ctx = AgentContext.of(AgentIntent.DAILY_DIGEST, null);
        AgentStep step = mock(AgentStep.class);
        when(step.execute(ctx)).thenReturn(ctx);

        AgentContext result = retryManager.executeWithRetry(step, ctx);

        verify(step, times(1)).execute(ctx);
    }

    @Test
    void executeWithRetry_rateLimitRetries_threeAttempts() {
        AgentContext ctx = AgentContext.of(AgentIntent.DAILY_DIGEST, null);
        AgentStep step = mock(AgentStep.class);
        AiCallException rateLimitEx = new AiCallException(AiFailureType.RATE_LIMIT, "test", "rate limited");
        when(step.execute(any())).thenThrow(rateLimitEx);
        when(fallbackPolicy.shouldRetry(AiFailureType.RATE_LIMIT)).thenReturn(true);
        when(fallbackPolicy.retryDelayMs(any(), anyInt())).thenReturn(0L);

        assertThatThrownBy(() -> retryManager.executeWithRetry(step, ctx))
                .isInstanceOf(AiCallException.class);

        verify(step, times(3)).execute(any());
    }

    @Test
    void executeWithRetry_lowConfidence_noRetry() {
        AgentContext ctx = AgentContext.of(AgentIntent.RESUME_MATCHING, 1L);
        AgentStep step = mock(AgentStep.class);
        AiCallException lowConfEx = new AiCallException(AiFailureType.LOW_CONFIDENCE, "test", "low confidence");
        when(step.execute(any())).thenThrow(lowConfEx);
        when(fallbackPolicy.shouldRetry(AiFailureType.LOW_CONFIDENCE)).thenReturn(false);

        assertThatThrownBy(() -> retryManager.executeWithRetry(step, ctx))
                .isInstanceOf(AiCallException.class);

        verify(step, times(1)).execute(any());
    }
}

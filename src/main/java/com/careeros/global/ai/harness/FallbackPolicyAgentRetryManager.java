package com.careeros.global.ai.harness;

import com.careeros.global.ai.AiCallException;
import com.careeros.global.ai.AiFallbackPolicy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

@Component
@Primary
@RequiredArgsConstructor
@Slf4j
public class FallbackPolicyAgentRetryManager implements AgentRetryManager {

    private static final int MAX_ATTEMPTS = 3;

    private final AiFallbackPolicy fallbackPolicy;

    @Override
    public AgentContext executeWithRetry(AgentStep step, AgentContext ctx) {
        AiCallException lastException = null;
        for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
            try {
                return step.execute(ctx);
            } catch (AiCallException e) {
                lastException = e;
                if (!fallbackPolicy.shouldRetry(e.getFailureType())) {
                    throw e;
                }
                long delayMs = fallbackPolicy.retryDelayMs(e.getFailureType(), attempt);
                if (delayMs > 0) {
                    try {
                        Thread.sleep(delayMs);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        throw e;
                    }
                }
                log.warn("Step '{}' attempt {}/{} failed: {} — retrying",
                        step.name(), attempt + 1, MAX_ATTEMPTS, e.getMessage());
            }
        }
        throw lastException;
    }
}

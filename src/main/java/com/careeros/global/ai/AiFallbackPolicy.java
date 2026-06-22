package com.careeros.global.ai;

import org.springframework.stereotype.Component;

@Component
public class AiFallbackPolicy {

    public boolean shouldRetry(AiFailureType type) {
        return switch (type) {
            case TIMEOUT, RATE_LIMIT, PROVIDER_ERROR, INVALID_JSON, SCHEMA_VALIDATION_FAILED -> true;
            case LOW_CONFIDENCE -> false;
        };
    }

    public long retryDelayMs(AiFailureType type, int attempt) {
        if (type == AiFailureType.RATE_LIMIT) {
            return (long) Math.pow(2, attempt) * 1000L;
        }
        return 0L;
    }
}

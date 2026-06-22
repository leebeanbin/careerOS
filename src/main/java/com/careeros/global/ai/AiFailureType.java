package com.careeros.global.ai;

public enum AiFailureType {
    TIMEOUT,
    RATE_LIMIT,
    INVALID_JSON,
    SCHEMA_VALIDATION_FAILED,
    LOW_CONFIDENCE,
    PROVIDER_ERROR
}
package com.careeros.global.ai;

public class AiCallException extends RuntimeException {
    private final AiFailureType failureType;
    private final String useCase;

    public AiCallException(AiFailureType failureType, String useCase, String message) {
        super(message);
        this.failureType = failureType;
        this.useCase = useCase;
    }

    public AiCallException(AiFailureType failureType, String useCase, String message, Throwable cause) {
        super(message, cause);
        this.failureType = failureType;
        this.useCase = useCase;
    }

    public AiFailureType getFailureType() { return failureType; }
    public String getUseCase() { return useCase; }
}

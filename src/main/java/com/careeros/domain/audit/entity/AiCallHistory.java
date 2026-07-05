package com.careeros.domain.audit.entity;

import com.careeros.global.ai.AiFailureType;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;

@Document(collection = "ai_call_history")
@CompoundIndex(name = "useCase_success", def = "{'useCase': 1, 'success': 1}")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AiCallHistory {

    // operational telemetry, not training data — bounded retention is correct here
    // (contrast GapRankerSample, which must NEVER expire)
    private static final int RETENTION_DAYS = 90;

    @Id private String id;
    private String useCase;
    private String model;
    private boolean success;
    private AiFailureType failureType;
    private int tokensUsed;
    private long durationMs;
    @Indexed(expireAfterSeconds = RETENTION_DAYS * 24 * 60 * 60)
    private LocalDateTime calledAt;

    public static AiCallHistory success(String useCase, String model, int tokensUsed, long durationMs) {
        AiCallHistory h = new AiCallHistory();
        h.useCase = useCase;
        h.model = model;
        h.success = true;
        h.tokensUsed = tokensUsed;
        h.durationMs = durationMs;
        h.calledAt = LocalDateTime.now();
        return h;
    }

    public static AiCallHistory failure(String useCase, String model, AiFailureType failureType, long durationMs) {
        AiCallHistory h = new AiCallHistory();
        h.useCase = useCase;
        h.model = model;
        h.success = false;
        h.failureType = failureType;
        h.durationMs = durationMs;
        h.calledAt = LocalDateTime.now();
        return h;
    }
}

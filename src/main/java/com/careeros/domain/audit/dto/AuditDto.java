package com.careeros.domain.audit.dto;

import com.careeros.domain.audit.entity.AiCallHistory;
import java.time.LocalDateTime;

public class AuditDto {

    public record AiCallHistoryResponse(
            String id,
            String useCase,
            String model,
            boolean success,
            String failureType,
            int tokensUsed,
            long durationMs,
            LocalDateTime calledAt
    ) {
        public static AiCallHistoryResponse from(AiCallHistory h) {
            return new AiCallHistoryResponse(
                    h.getId(),
                    h.getUseCase(),
                    h.getModel(),
                    h.isSuccess(),
                    h.getFailureType() != null ? h.getFailureType().name() : null,
                    h.getTokensUsed(),
                    h.getDurationMs(),
                    h.getCalledAt()
            );
        }
    }

    public record AiCallStatsResponse(
            long totalCalls,
            long successfulCalls,
            long failedCalls,
            double successRate,
            long totalTokensUsed,
            double averageDurationMs
    ) {}
}

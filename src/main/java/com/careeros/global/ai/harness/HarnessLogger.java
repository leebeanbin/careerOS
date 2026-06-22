package com.careeros.global.ai.harness;

import com.careeros.domain.audit.entity.AiCallHistory;
import com.careeros.domain.audit.service.AuditService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class HarnessLogger {

    private final AuditService auditService;

    public void logStepStart(String runId, String stepName) {
        MDC.put("runId", runId);
        MDC.put("step", stepName);
        log.info("[harness] step={} started", stepName);
    }

    public void logStepSuccess(String runId, String stepName, long durationMs) {
        log.info("[harness] step={} completed durationMs={}", stepName, durationMs);
        auditService.recordAiCall(AiCallHistory.success(stepName, "harness", 0, durationMs));
        MDC.remove("step");
    }

    public void logStepFailure(String runId, String stepName, long durationMs, Exception e) {
        log.error("[harness] step={} failed durationMs={} error={}", stepName, durationMs, e.getMessage());
        MDC.remove("step");
    }

    public void clearMdc(String runId) {
        MDC.remove("runId");
        MDC.remove("step");
    }
}

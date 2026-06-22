package com.careeros.global.ai.harness;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

@Component
@Primary
@RequiredArgsConstructor
@Slf4j
public class SequentialAgentWorkflowEngine implements AgentWorkflowEngine {

    private final AgentRetryManager retryManager;
    private final HarnessLogger harnessLogger;

    @Override
    public AgentContext execute(AgentPlan plan, AgentContext ctx) {
        AgentContext current = ctx;
        for (AgentStep step : plan.steps()) {
            harnessLogger.logStepStart(current.runId(), step.name());
            long start = System.currentTimeMillis();
            try {
                current = retryManager.executeWithRetry(step, current);
                harnessLogger.logStepSuccess(current.runId(), step.name(), System.currentTimeMillis() - start);
            } catch (Exception e) {
                harnessLogger.logStepFailure(current.runId(), step.name(), System.currentTimeMillis() - start, e);
                throw e;
            }
        }
        return current;
    }
}

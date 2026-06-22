package com.careeros.global.ai.harness;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class HarnessEngineImpl implements HarnessEngine {

    private final AgentContextBuilder contextBuilder;
    private final AgentPlanner planner;
    private final AgentWorkflowEngine workflowEngine;
    private final AgentMemory agentMemory;
    private final HarnessLogger harnessLogger;

    @Override
    public AgentContext execute(AgentIntent intent, Long userId) {
        AgentContext ctx = contextBuilder.build(intent, userId);
        log.info("[harness] engine started intent={} runId={}", intent, ctx.runId());
        try {
            AgentPlan plan = planner.plan(intent);
            return workflowEngine.execute(plan, ctx);
        } finally {
            agentMemory.clear(ctx.runId());
            harnessLogger.clearMdc(ctx.runId());
        }
    }
}

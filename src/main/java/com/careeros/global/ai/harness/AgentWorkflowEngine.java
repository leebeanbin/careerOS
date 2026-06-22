package com.careeros.global.ai.harness;

public interface AgentWorkflowEngine {
    AgentContext execute(AgentPlan plan, AgentContext ctx);
}

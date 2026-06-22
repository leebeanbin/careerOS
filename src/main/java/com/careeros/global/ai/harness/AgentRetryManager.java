package com.careeros.global.ai.harness;

public interface AgentRetryManager {
    AgentContext executeWithRetry(AgentStep step, AgentContext ctx);
}

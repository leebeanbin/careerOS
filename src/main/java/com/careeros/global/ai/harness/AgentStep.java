package com.careeros.global.ai.harness;

public interface AgentStep {
    String name();
    AgentContext execute(AgentContext ctx);
}

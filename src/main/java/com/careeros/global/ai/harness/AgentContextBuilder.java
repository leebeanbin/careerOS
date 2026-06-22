package com.careeros.global.ai.harness;

public interface AgentContextBuilder {
    AgentContext build(AgentIntent intent, Long userId);
}

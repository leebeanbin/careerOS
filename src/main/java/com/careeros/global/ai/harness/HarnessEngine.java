package com.careeros.global.ai.harness;

public interface HarnessEngine {
    AgentContext execute(AgentIntent intent, Long userId);
}

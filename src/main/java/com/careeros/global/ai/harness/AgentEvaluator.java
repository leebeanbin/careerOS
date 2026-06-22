package com.careeros.global.ai.harness;

public interface AgentEvaluator {
    <T> T evaluate(String rawOutput, Class<T> type, String stepName);
}

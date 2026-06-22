package com.careeros.global.ai.harness;

public interface AgentMemory {
    void put(String runId, String key, Object value);
    <T> T get(String runId, String key);
    void clear(String runId);
}

package com.careeros.global.ai.harness;

import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class InMemoryAgentMemory implements AgentMemory {

    private final Map<String, Map<String, Object>> store = new ConcurrentHashMap<>();

    @Override
    public void put(String runId, String key, Object value) {
        store.computeIfAbsent(runId, k -> new ConcurrentHashMap<>()).put(key, value);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> T get(String runId, String key) {
        Map<String, Object> run = store.get(runId);
        return run == null ? null : (T) run.get(key);
    }

    @Override
    public void clear(String runId) {
        store.remove(runId);
    }
}

package com.careeros.global.ai.harness;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public record AgentContext(
        AgentIntent intent,
        String runId,
        Long userId,
        Map<String, Object> data
) {
    public static AgentContext of(AgentIntent intent, Long userId) {
        return new AgentContext(intent, UUID.randomUUID().toString(), userId, Map.of());
    }

    public AgentContext with(String key, Object value) {
        Map<String, Object> updated = new HashMap<>(data);
        updated.put(key, value);
        return new AgentContext(intent, runId, userId, Map.copyOf(updated));
    }

    public AgentContext without(String key) {
        Map<String, Object> updated = new HashMap<>(data);
        updated.remove(key);
        return new AgentContext(intent, runId, userId, Map.copyOf(updated));
    }

    @SuppressWarnings("unchecked")
    public <T> T get(String key) {
        return (T) data.get(key);
    }

    public boolean has(String key) {
        return data.containsKey(key);
    }
}

package com.careeros.global.ai.harness;

import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Component
public class AgentToolRegistry {

    private final List<AgentTool<?, ?>> tools;
    private Map<String, AgentTool<?, ?>> registry;

    public AgentToolRegistry(List<AgentTool<?, ?>> tools) {
        this.tools = tools;
    }

    @PostConstruct
    void init() {
        registry = tools.stream().collect(Collectors.toMap(AgentTool::name, t -> t));
    }

    @SuppressWarnings("unchecked")
    public <I, O> AgentTool<I, O> get(String name) {
        AgentTool<?, ?> tool = registry.get(name);
        if (tool == null) throw new IllegalArgumentException("Unknown agent tool: " + name);
        return (AgentTool<I, O>) tool;
    }

    public boolean has(String name) {
        return registry.containsKey(name);
    }
}

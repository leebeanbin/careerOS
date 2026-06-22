package com.careeros.global.ai.harness.context;

import com.careeros.global.ai.harness.AgentContext;
import org.springframework.stereotype.Component;

@Component
public class ContextPruner {

    public AgentContext prune(AgentContext ctx, String... keys) {
        AgentContext result = ctx;
        for (String key : keys) {
            result = result.without(key);
        }
        return result;
    }
}

package com.careeros.global.ai.harness;

import com.careeros.global.ai.AiJsonParser;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

@Component
@Primary
@RequiredArgsConstructor
public class DefaultAgentEvaluator implements AgentEvaluator {

    private final AiJsonParser aiJsonParser;

    @Override
    public <T> T evaluate(String rawOutput, Class<T> type, String stepName) {
        return aiJsonParser.parse(rawOutput, type);
    }
}

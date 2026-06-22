package com.careeros.global.ai.harness.tool;

import com.careeros.global.ai.AiStructuredExtractor;
import com.careeros.global.ai.harness.AgentTool;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class GenerateNarrativeTool implements AgentTool<GenerateNarrativeTool.Input, String> {

    private final AiStructuredExtractor aiStructuredExtractor;

    public record Input(String candidateSummary, String jobDescription) {}

    @Override
    public String name() {
        return "ai.explainMatch";
    }

    @Override
    public String invoke(Input input) {
        return aiStructuredExtractor.explainMatch(input.candidateSummary(), input.jobDescription());
    }
}

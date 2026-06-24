package com.careeros.global.ai.harness.tool;

import com.careeros.global.ai.AiCallException;
import com.careeros.global.ai.AiClient;
import com.careeros.global.ai.harness.AgentTool;
import com.careeros.global.ai.harness.HarnessProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class GenerateNarrativeTool implements AgentTool<GenerateNarrativeTool.Input, String> {

    private static final String SYSTEM_PROMPT =
            "You are a career advisor. Explain in 2-3 concise sentences why this candidate is a good match " +
            "for this job, focusing on specific skill overlaps and experience relevance. " +
            "Return only plain text — no markdown, no headers, no bullets.";

    private static final String FALLBACK = "This role matches your technical skills and experience profile.";

    private final AiClient aiClient;
    private final HarnessProperties harnessProperties;

    public record Input(String candidateSummary, String jobDescription) {}

    @Override
    public String name() {
        return "ai.explainMatch";
    }

    @Override
    public String invoke(Input input) {
        String model = harnessProperties.modelFor("generate-narrative");
        String content = "Candidate: " + input.candidateSummary() + "\n\nJob: " + input.jobDescription();
        try {
            return aiClient.call(model, SYSTEM_PROMPT, content, "NARRATIVE").content().trim();
        } catch (AiCallException e) {
            return FALLBACK;
        }
    }
}

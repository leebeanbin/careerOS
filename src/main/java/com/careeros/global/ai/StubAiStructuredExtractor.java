package com.careeros.global.ai;

import com.careeros.domain.job.dto.NormalizedJobData;
import com.careeros.domain.resume.entity.ResumeAnalysisResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@ConditionalOnProperty(name = "app.ai.provider", havingValue = "mock")
@Slf4j
public class StubAiStructuredExtractor implements AiStructuredExtractor {

    @Override
    public ResumeAnalysisResult analyzeResume(String extractedText) {
        log.debug("StubAiStructuredExtractor: returning stub analysis result");
        return ResumeAnalysisResult.stub();
    }

    @Override
    public NormalizedJobData normalizeJob(String title, String description, String country) {
        log.debug("StubAiStructuredExtractor: returning stub job normalization for title={}", title);
        return NormalizedJobData.unknown();
    }

    @Override
    public String explainMatch(String candidateSummary, String jobDescription) {
        return "This role aligns with your skills and experience.";
    }

    @Override
    public List<String> extractGithubSkills(String readmeContent) {
        return List.of();
    }
}

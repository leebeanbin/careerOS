package com.careeros.global.ai;

import com.careeros.domain.job.dto.NormalizedJobData;
import com.careeros.domain.resume.dto.ResumeDto;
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
    public List<String> extractGithubSkills(String readmeContent) {
        return List.of();
    }

    @Override
    public RepoRubricPayload scoreRepositoryRubric(String combinedContent) {
        return new RepoRubricPayload(List.of());
    }

    @Override
    public AdvisorReportPayload generateAdvisorReport(String candidateProfileJson, String topJobsJson) {
        log.debug("StubAiStructuredExtractor: returning stub advisor report");
        return new AdvisorReportPayload(
                "커리어 요약 (Stub)",
                "스텁 어드바이저 리포트입니다.",
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                List.of()
        );
    }

    @Override
    public ResumeDto.LayoutReviewResponse reviewResumeLayout(String base64Image, String resumeId) {
        return new ResumeDto.LayoutReviewResponse(
                resumeId, "GOOD",
                List.of("Clear structure", "Good use of whitespace"),
                List.of("Add more action verbs"),
                true, "stub"
        );
    }
}

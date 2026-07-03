package com.careeros.global.ai;

import com.careeros.domain.job.dto.NormalizedJobData;
import com.careeros.domain.resume.dto.ResumeDto;
import com.careeros.domain.resume.entity.ResumeAnalysisResult;

import java.util.List;

public interface AiStructuredExtractor {
    ResumeAnalysisResult analyzeResume(String extractedText);
    NormalizedJobData normalizeJob(String title, String description, String country);
    GithubRepoAnalysisPayload analyzeGithubRepository(String combinedContent);
    AdvisorReportPayload generateAdvisorReport(String candidateProfileJson, String topJobsJson);
    ResumeDto.LayoutReviewResponse reviewResumeLayout(String base64Image, String resumeId);
}

package com.careeros.global.ai;

import com.careeros.domain.audit.entity.AiCallHistory;
import com.careeros.domain.audit.service.AuditService;
import com.careeros.domain.job.dto.NormalizedJobData;
import com.careeros.domain.resume.dto.ResumeDto;
import com.careeros.domain.resume.entity.ResumeAnalysisResult;
import com.careeros.domain.resume.service.ResumeAnalysisValidator;
import com.careeros.global.exception.DomainException;
import com.careeros.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@ConditionalOnExpression("'${app.ai.provider:openai}' != 'mock'")
@RequiredArgsConstructor
@Slf4j
public class AiStructuredExtractorImpl implements AiStructuredExtractor {

    private static final String RESUME_USE_CASE = "RESUME_ANALYSIS";

    private static final String RESUME_SYSTEM_PROMPT = """
            You are an expert resume parser. Extract structured information from the given resume text.
            Return ONLY a JSON object with exactly this structure (no markdown, no code blocks, no explanation):
            {
              "basics": {
                "name": "Full Name",
                "email": "email@example.com",
                "phone": "010-0000-0000",
                "summary": "2-3 sentence professional summary",
                "targetRole": "Backend Engineer",
                "links": ["https://github.com/user", "https://linkedin.com/in/user"]
              },
              "extractedSkillNames": ["skill1", "skill2"],
              "workExperiences": [
                {"companyName": "Company", "title": "Title", "startDate": "YYYY-MM", "endDate": "YYYY-MM", "description": "Key responsibilities and achievements", "skills": ["skill"]}
              ],
              "educations": [
                {"institution": "University", "degree": "Bachelor", "major": "Computer Science", "graduationDate": "YYYY-MM"}
              ],
              "projects": [
                {"name": "Project Name", "description": "Brief description", "skills": ["tech"]}
              ],
              "warnings": []
            }
            basics.name and basics.email are required. Use empty arrays for missing sections. Use "present" for endDate if still employed.
            """;

    private final AiClient aiClient;
    private final AiJsonParser aiJsonParser;
    private final AiFallbackPolicy fallbackPolicy;
    private final AuditService auditService;
    private final AiProviderProperties props;
    private final ResumeAnalysisValidator resumeValidator;

    @Override
    public ResumeAnalysisResult analyzeResume(String extractedText) {
        String model = props.getModel().getExtraction();
        String userContent = "Resume text:\n\n" + (extractedText == null || extractedText.isBlank()
                ? "(empty — extract what you can)"
                : extractedText);
        String systemPrompt = RESUME_SYSTEM_PROMPT;
        int maxRetries = props.getMaxRetries();
        AiCallException lastException = null;

        for (int attempt = 0; attempt <= maxRetries; attempt++) {
            long startMs = System.currentTimeMillis();
            try {
                AiClient.AiClientResponse response = aiClient.call(model, systemPrompt, userContent, RESUME_USE_CASE);
                // strip ```json fences BEFORE raw validation — parse() strips them too,
                // so validating the unstripped content would reject valid fenced output
                String cleanedJson = aiJsonParser.stripMarkdownCodeBlock(response.content());
                resumeValidator.validateRawJson(cleanedJson);
                AiResumeResponse dto = aiJsonParser.parse(cleanedJson, AiResumeResponse.class);
                auditService.recordAiCall(AiCallHistory.success(RESUME_USE_CASE, model, response.tokensUsed(), elapsed(startMs)));
                return toResult(dto);
            } catch (AiCallException e) {
                auditService.recordAiCall(AiCallHistory.failure(RESUME_USE_CASE, model, e.getFailureType(), elapsed(startMs)));
                lastException = e;
                log.warn("AI call attempt {}/{} failed: type={} msg={}", attempt + 1, maxRetries + 1, e.getFailureType(), e.getMessage());

                if (!fallbackPolicy.shouldRetry(e.getFailureType()) || attempt >= maxRetries) break;

                long delay = fallbackPolicy.retryDelayMs(e.getFailureType(), attempt);
                if (delay > 0) sleepQuietly(delay);

                if (e.getFailureType() == AiFailureType.INVALID_JSON) {
                    systemPrompt = systemPrompt + "\n\nCRITICAL: Return ONLY valid JSON. No markdown, no text outside JSON.";
                } else if (e.getFailureType() == AiFailureType.SCHEMA_VALIDATION_FAILED) {
                    systemPrompt = systemPrompt + "\n\nCRITICAL: Response must include extractedSkillNames (non-empty array), basics.name, basics.email, and workExperiences.";
                }
            }
        }

        throw new DomainException(ErrorCode.RESUME_ANALYSIS_FAILED,
                "AI 분석 실패 (시도 횟수: " + (maxRetries + 1) + "): " +
                (lastException != null ? lastException.getMessage() : "unknown"));
    }

    private ResumeAnalysisResult toResult(AiResumeResponse dto) {
        return ResumeAnalysisResult.of(
                dto.basics(),
                dto.extractedSkillNames() != null ? dto.extractedSkillNames() : List.of(),
                dto.workExperiences() != null ? dto.workExperiences() : List.of(),
                dto.educations() != null ? dto.educations() : List.of(),
                dto.projects() != null ? dto.projects() : List.of(),
                dto.warnings() != null ? dto.warnings() : List.of()
        );
    }

    private static long elapsed(long startMs) {
        return System.currentTimeMillis() - startMs;
    }

    private static void sleepQuietly(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private record AiResumeResponse(
            ResumeAnalysisResult.Basics basics,
            List<String> extractedSkillNames,
            List<ResumeAnalysisResult.WorkExperience> workExperiences,
            List<ResumeAnalysisResult.Education> educations,
            List<ResumeAnalysisResult.ProjectSummary> projects,
            List<String> warnings
    ) {}

    // ── Job Normalization ──────────────────────────────────────────────────────

    private static final String JOB_NORMALIZATION_USE_CASE = "JOB_NORMALIZATION";

    private static final String JOB_NORMALIZATION_SYSTEM_PROMPT = """
            You are an expert job posting parser. Analyze the given job posting and extract structured metadata.
            Return ONLY a JSON object with exactly this structure (no markdown, no code blocks, no explanation):
            {
              "roleCategory": "BACKEND_ENGINEER",
              "remoteType": "REMOTE",
              "employmentType": "FULL_TIME",
              "experienceLevel": "MID",
              "requiredSkills": ["Java", "Spring Boot", "PostgreSQL"],
              "preferredSkills": ["Kubernetes", "Redis"],
              "warnings": []
            }
            roleCategory must be one of: BACKEND_ENGINEER, FRONTEND_ENGINEER, FULLSTACK_ENGINEER, MOBILE_ENGINEER,
              DATA_ENGINEER, ML_ENGINEER, DEVOPS_ENGINEER, SECURITY_ENGINEER, QA_ENGINEER, UNKNOWN.
            remoteType must be one of: REMOTE, HYBRID, ON_SITE, UNKNOWN.
            employmentType must be one of: FULL_TIME, PART_TIME, CONTRACT, INTERNSHIP, UNKNOWN.
            experienceLevel must be one of: JUNIOR, MID, SENIOR, LEAD, UNKNOWN.
            Use UNKNOWN when information is unclear. requiredSkills and preferredSkills should be technology names only.
            """;

    @Override
    public NormalizedJobData normalizeJob(String title, String description, String country) {
        String model = props.getModel().getExtraction();
        String userContent = "Job title: " + title + "\nCountry: " + country
                + "\n\nJob description:\n" + (description == null ? "(empty)" : description);
        String systemPrompt = JOB_NORMALIZATION_SYSTEM_PROMPT;
        int maxRetries = props.getMaxRetries();
        AiCallException lastException = null;

        for (int attempt = 0; attempt <= maxRetries; attempt++) {
            long startMs = System.currentTimeMillis();
            try {
                AiClient.AiClientResponse response = aiClient.call(model, systemPrompt, userContent, JOB_NORMALIZATION_USE_CASE);
                AiJobNormalizationResponse dto = aiJsonParser.parse(response.content(), AiJobNormalizationResponse.class);
                auditService.recordAiCall(AiCallHistory.success(JOB_NORMALIZATION_USE_CASE, model, response.tokensUsed(), elapsed(startMs)));
                return toNormalizedJobData(dto);
            } catch (AiCallException e) {
                auditService.recordAiCall(AiCallHistory.failure(JOB_NORMALIZATION_USE_CASE, model, e.getFailureType(), elapsed(startMs)));
                lastException = e;
                log.warn("Job normalization AI attempt {}/{} failed: {}", attempt + 1, maxRetries + 1, e.getMessage());
                if (!fallbackPolicy.shouldRetry(e.getFailureType()) || attempt >= maxRetries) break;
                long delay = fallbackPolicy.retryDelayMs(e.getFailureType(), attempt);
                if (delay > 0) sleepQuietly(delay);
                if (e.getFailureType() == AiFailureType.INVALID_JSON) {
                    systemPrompt = systemPrompt + "\n\nCRITICAL: Return ONLY valid JSON. No markdown, no text outside JSON.";
                }
            }
        }

        log.warn("Job normalization failed after retries, using UNKNOWN fallback. title={}", title);
        return NormalizedJobData.unknown();
    }

    private NormalizedJobData toNormalizedJobData(AiJobNormalizationResponse dto) {
        return new NormalizedJobData(
                dto.roleCategory() != null ? dto.roleCategory() : "UNKNOWN",
                dto.remoteType() != null ? dto.remoteType() : "UNKNOWN",
                dto.employmentType() != null ? dto.employmentType() : "UNKNOWN",
                dto.experienceLevel() != null ? dto.experienceLevel() : "UNKNOWN",
                dto.requiredSkills() != null ? dto.requiredSkills() : List.of(),
                dto.preferredSkills() != null ? dto.preferredSkills() : List.of(),
                dto.warnings() != null ? dto.warnings() : List.of()
        );
    }

    private record AiJobNormalizationResponse(
            String roleCategory,
            String remoteType,
            String employmentType,
            String experienceLevel,
            List<String> requiredSkills,
            List<String> preferredSkills,
            List<String> warnings
    ) {}

    // ── GitHub Skill Extraction ──────────────────────────────────────────────────

    private static final String GITHUB_SKILL_USE_CASE = "GITHUB_SKILL_EXTRACTION";

    private static final String GITHUB_SKILL_SYSTEM_PROMPT = """
            Analyze the provided repository files and return a JSON array of technology skill names found.
            Files are separated by === path === headers. Analyze all provided files, not just README.
            Return ONLY a JSON array like: ["Java", "Spring Boot", "Docker"]
            Include only concrete technologies, frameworks, and tools. No soft skills.
            """;

    @Override
    public List<String> extractGithubSkills(String readmeContent) {
        if (readmeContent == null || readmeContent.isBlank()) return List.of();
        String model = props.getModel().getExtraction();
        long startMs = System.currentTimeMillis();
        try {
            AiClient.AiClientResponse response = aiClient.call(
                    model, GITHUB_SKILL_SYSTEM_PROMPT, readmeContent, GITHUB_SKILL_USE_CASE);
            auditService.recordAiCall(AiCallHistory.success(
                    GITHUB_SKILL_USE_CASE, model, response.tokensUsed(), elapsed(startMs)));
            return aiJsonParser.parseList(response.content());
        } catch (AiCallException e) {
            auditService.recordAiCall(AiCallHistory.failure(
                    GITHUB_SKILL_USE_CASE, model, e.getFailureType(), elapsed(startMs)));
            log.warn("GitHub skill extraction failed, returning empty: {}", e.getMessage());
            return List.of();
        }
    }

    // ── Repository Rubric Scoring (Layer B: LLM Judge) ──────────────────────────

    private static final String REPO_RUBRIC_USE_CASE = "REPO_RUBRIC_SCORING";

    private static final String REPO_RUBRIC_SYSTEM_PROMPT = """
            You are a senior engineer reviewing a repository as a hiring portfolio.
            Files are separated by === path === headers; a path list shows the repo structure.
            Score each category 0-5 based ONLY on visible evidence. Return ONLY this JSON:
            {
              "rubrics": [
                {"category":"Testing","score":2,"reason":"test directory exists but only a context-load test"},
                {"category":"Documentation","score":3,"reason":"README explains setup but no API docs"},
                {"category":"Deployment","score":4,"reason":"Dockerfile and CI workflow present"},
                {"category":"Architecture","score":3,"reason":"layered packages but no domain separation"}
              ]
            }
            Exactly these 4 categories: Testing, Documentation, Deployment, Architecture.
            Keep each reason under 20 words. Score 0 when no evidence exists.
            """;

    @Override
    public RepoRubricPayload scoreRepositoryRubric(String combinedContent) {
        if (combinedContent == null || combinedContent.isBlank()) {
            return new RepoRubricPayload(List.of());
        }
        String model = props.getModel().getExtraction();
        long startMs = System.currentTimeMillis();
        try {
            AiClient.AiClientResponse response = aiClient.call(
                    model, REPO_RUBRIC_SYSTEM_PROMPT, combinedContent, REPO_RUBRIC_USE_CASE);
            auditService.recordAiCall(AiCallHistory.success(
                    REPO_RUBRIC_USE_CASE, model, response.tokensUsed(), elapsed(startMs)));
            return aiJsonParser.parse(response.content(), RepoRubricPayload.class);
        } catch (AiCallException e) {
            auditService.recordAiCall(AiCallHistory.failure(
                    REPO_RUBRIC_USE_CASE, model, e.getFailureType(), elapsed(startMs)));
            log.warn("Repo rubric scoring failed, returning empty: {}", e.getMessage());
            return new RepoRubricPayload(List.of());
        }
    }

    // ── Advisor Report Generation ────────────────────────────────────────────────

    private static final String ADVISOR_REPORT_USE_CASE = "ADVISOR_REPORT";

    private static final String ADVISOR_REPORT_SYSTEM_PROMPT = """
            You are an AI career advisor. Given a candidate profile and their top job matches,
            generate a structured career report. Return ONLY a JSON object with this structure:
            {
              "headline": "Short 1-line career summary",
              "summary": "2-3 sentence career narrative highlighting strengths and focus area",
              "recommendedJobs": [
                {"jobId":"id","title":"title","companyName":"corp","score":85.0,"applyUrl":"url","narrative":"1-2 sentences why this job fits"}
              ],
              "missingSkills": [
                {"skillName":"Kubernetes","priority":1,"reason":"Required in 3 of your top matches","gapType":"SKILL_GAP"}
              ],
              "nextActions": [
                {"priority":"HIGH","type":"SKILL_GAP","description":"Learn Kubernetes basics","skillName":"Kubernetes"}
              ],
              "resumeSuggestions": [
                {"section":"workExperience","current":"Redis를 활용한 캐싱 구현","improved":"Redis 캐싱으로 조회 응답시간 40% 개선 (TTL 전략 및 cache-aside 패턴 적용)","reason":"성능 수치와 설계 근거를 추가해 증거력을 높임"}
              ],
              "learningRoadmap": [
                {"week":1,"focus":"Kubernetes 기초","actions":["로컬 minikube 클러스터 구성","기존 프로젝트 Deployment 매니페스트 작성"]},
                {"week":2,"focus":"CI/CD 연결","actions":["GitHub Actions로 이미지 빌드/푸시","k8s 배포 자동화"]}
              ]
            }
            The candidate profile input contains:
            - skills[]: each with "strength" (STRONG/MODERATE/WEAK) and "evidenceScore" (0-5).
              evidenceScore meaning: 0-1 = resume claim only, 2-3 = some GitHub evidence, 4-5 = strong GitHub proof.
            - experiences[]: recent work history with company, title, and description.
            - repoQuality: average 0-5 scores across the candidate's GitHub repos
              (Testing, Documentation, Deployment, Architecture). Low scores suggest
              EXECUTION_GAP (Testing) or DOCUMENTATION_GAP (Documentation).
            Use evidenceScore to distinguish EVIDENCE_GAP from DEPTH_GAP, and use experience
            descriptions to personalize the summary and job narratives.
            Gap type classification for missingSkills:
            - SKILL_GAP: candidate has no experience with this skill
            - EVIDENCE_GAP: candidate claims the skill on resume but no GitHub proof exists (evidenceScore < 2)
            - DEPTH_GAP: GitHub shows keyword mentions only, no real implementation evidence
            - MARKET_GAP: skill is required by 3+ job postings in their matches
            - ROLE_FIT_GAP: portfolio narrative does not match the target role
            - EXECUTION_GAP: projects lack tests or run instructions, hard to verify
            - DOCUMENTATION_GAP: missing API docs, ERD, or architecture documentation
            resumeSuggestions: rewrite 2-3 weak resume sentences using the experiences[] descriptions.
            Each "improved" version must add measurable outcomes or design reasoning — never invent facts
            not present in the profile; if no numbers exist, suggest documenting them instead.
            learningRoadmap: a 2-4 week plan targeting the top missing skills, 2-3 concrete actions per week.
            Keep each narrative under 30 words. List at most 5 recommended jobs, 5 missing skills, 3 next actions.
            """;

    @Override
    public AdvisorReportPayload generateAdvisorReport(String candidateProfileJson, String topJobsJson) {
        String model = props.getModel().getAdvisor();
        String userContent = "Candidate profile:\n" + candidateProfileJson
                + "\n\nTop job matches:\n" + topJobsJson;
        long startMs = System.currentTimeMillis();
        try {
            AiClient.AiClientResponse response = aiClient.call(
                    model, ADVISOR_REPORT_SYSTEM_PROMPT, userContent, ADVISOR_REPORT_USE_CASE);
            auditService.recordAiCall(AiCallHistory.success(
                    ADVISOR_REPORT_USE_CASE, model, response.tokensUsed(), elapsed(startMs)));
            return aiJsonParser.parse(response.content(), AdvisorReportPayload.class);
        } catch (AiCallException e) {
            auditService.recordAiCall(AiCallHistory.failure(
                    ADVISOR_REPORT_USE_CASE, model, e.getFailureType(), elapsed(startMs)));
            log.warn("Advisor report AI call failed: {}", e.getMessage());
            throw e;
        }
    }

    // ── Resume Layout Review (Vision) ─────────────────────────────────────────────

    private static final String LAYOUT_REVIEW_USE_CASE = "RESUME_LAYOUT_REVIEW";

    private static final String LAYOUT_REVIEW_SYSTEM_PROMPT = """
            You are a resume layout expert. Analyze the resume image and evaluate its visual design and ATS compatibility.
            Return ONLY a JSON object with exactly this structure (no markdown, no code blocks):
            {
              "overallRating": "GOOD",
              "strengths": ["Clear section headers", "Consistent font sizes"],
              "improvements": ["Add more whitespace between sections", "Use bullet points consistently"],
              "atsCompatible": true
            }
            overallRating must be one of: EXCELLENT, GOOD, NEEDS_IMPROVEMENT.
            strengths and improvements should be concise, actionable strings (max 5 each).
            atsCompatible is true if the layout uses standard sections and avoids tables/graphics that confuse ATS.
            """;

    @Override
    public ResumeDto.LayoutReviewResponse reviewResumeLayout(String base64Image, String resumeId) {
        String model = props.getModel().getVision();
        long startMs = System.currentTimeMillis();
        try {
            AiClient.AiClientResponse response = aiClient.callWithImage(
                    model, LAYOUT_REVIEW_SYSTEM_PROMPT, base64Image, LAYOUT_REVIEW_USE_CASE);
            auditService.recordAiCall(AiCallHistory.success(
                    LAYOUT_REVIEW_USE_CASE, model, response.tokensUsed(), elapsed(startMs)));
            AiLayoutReviewResponse dto = aiJsonParser.parse(response.content(), AiLayoutReviewResponse.class);
            return new ResumeDto.LayoutReviewResponse(
                    resumeId,
                    dto.overallRating() != null ? dto.overallRating() : "NEEDS_IMPROVEMENT",
                    dto.strengths() != null ? dto.strengths() : List.of(),
                    dto.improvements() != null ? dto.improvements() : List.of(),
                    dto.atsCompatible(),
                    model
            );
        } catch (AiCallException e) {
            auditService.recordAiCall(AiCallHistory.failure(
                    LAYOUT_REVIEW_USE_CASE, model, e.getFailureType(), elapsed(startMs)));
            log.warn("Resume layout review failed: {}", e.getMessage());
            throw e;
        }
    }

    private record AiLayoutReviewResponse(
            String overallRating,
            List<String> strengths,
            List<String> improvements,
            boolean atsCompatible
    ) {}
}

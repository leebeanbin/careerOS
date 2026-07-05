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
                "links": []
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
            Extract ONLY values present in the resume text — never invent or copy placeholder values.
            WRONG: resume has no links -> "links": ["https://github.com/user", "https://linkedin.com/in/user"] (copied from this instruction, not from the resume)
            RIGHT: resume has no links -> "links": []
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
                // normalize (think blocks, fences, prose) BEFORE raw validation —
                // parse() normalizes too, so validating raw content would reject valid output
                String cleanedJson = aiJsonParser.normalizeModelOutput(response.content());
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
              "roleCategory": "<one of the categories below>",
              "remoteType": "<one of the types below>",
              "employmentType": "<one of the types below>",
              "experienceLevel": "<one of the levels below>",
              "requiredSkills": ["<skill actually named in this posting>"],
              "preferredSkills": ["<skill actually named in this posting>"],
              "warnings": []
            }
            roleCategory must be one of: BACKEND_ENGINEER, FRONTEND_ENGINEER, FULLSTACK_ENGINEER, MOBILE_ENGINEER,
              DATA_ENGINEER, ML_ENGINEER, DEVOPS_ENGINEER, SECURITY_ENGINEER, QA_ENGINEER, UNKNOWN.
            remoteType must be one of: REMOTE, HYBRID, ON_SITE, UNKNOWN.
            employmentType must be one of: FULL_TIME, PART_TIME, CONTRACT, INTERNSHIP, UNKNOWN.
            experienceLevel must be one of: JUNIOR, MID, SENIOR, LEAD, UNKNOWN.
            Use UNKNOWN when information is unclear. requiredSkills and preferredSkills should be technology names only.
            WRONG: posting never mentions a database -> "requiredSkills": ["Java", "Spring Boot", "PostgreSQL"] (PostgreSQL was never in the text)
            RIGHT: posting never mentions a database -> "requiredSkills": ["Java", "Spring Boot"]
            """;

    @Override
    public NormalizedJobData normalizeJob(String title, String description, String country) {
        String model = props.getModel().getExtraction();
        // same budget pattern as repo files: a 40KB posting would blow the small-model
        // context; requirements/stack are front-loaded, so head-truncation loses little
        String cappedDescription = description == null ? "(empty)"
                : description.length() > 8_000 ? description.substring(0, 8_000) + "\n... (truncated)" : description;
        String userContent = "Job title: " + title + "\nCountry: " + country
                + "\n\nJob description:\n" + cappedDescription;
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

    // ── GitHub Repository Analysis (skills + rubric, ONE call per repo) ─────────

    private static final String GITHUB_REPO_USE_CASE = "GITHUB_REPO_ANALYSIS";

    private static final String GITHUB_REPO_SYSTEM_PROMPT = """
            You are a senior engineer reviewing a repository as a hiring portfolio.
            Files are separated by === path === headers; a path list shows the repo structure.
            Return ONLY this JSON (no markdown, no explanation):
            {
              "skills": ["<technology found in these files>"],
              "rubrics": [
                {"category":"<one of the 4 categories>","score":0,"reason":"<what you actually saw>"}
              ]
            }
            skills: concrete technologies, frameworks, and tools found in the files. No soft skills.
            rubrics: exactly these 4 categories — Testing, Documentation, Deployment, Architecture.
            Score 0-5 based ONLY on visible evidence; 0 when no evidence exists. Reasons under 20 words.
            The JSON above is a SHAPE ILLUSTRATION, not real content — every skill and reason must come
            from files actually present in THIS repository. Never copy a category description as if it
            were an observation.
            WRONG: repo has no test files -> {"category":"Testing","score":2,"reason":"test directory exists but only a context-load test"} (this sentence describes a DIFFERENT repo, not this one)
            RIGHT: repo has no test files -> {"category":"Testing","score":0,"reason":"no test directory or test files found"}
            """;

    @Override
    public GithubRepoAnalysisPayload analyzeGithubRepository(String combinedContent) {
        if (combinedContent == null || combinedContent.isBlank()) {
            return new GithubRepoAnalysisPayload(List.of(), List.of());
        }
        String model = props.getModel().getExtraction();
        long startMs = System.currentTimeMillis();
        try {
            AiClient.AiClientResponse response = aiClient.call(
                    model, GITHUB_REPO_SYSTEM_PROMPT, combinedContent, GITHUB_REPO_USE_CASE);
            auditService.recordAiCall(AiCallHistory.success(
                    GITHUB_REPO_USE_CASE, model, response.tokensUsed(), elapsed(startMs)));
            return aiJsonParser.parse(response.content(), GithubRepoAnalysisPayload.class);
        } catch (AiCallException e) {
            auditService.recordAiCall(AiCallHistory.failure(
                    GITHUB_REPO_USE_CASE, model, e.getFailureType(), elapsed(startMs)));
            log.warn("GitHub repo AI analysis failed: {}", e.getMessage());
            throw e;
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
                {"section":"<section from profile>","current":"<original sentence>","improved":"<rewritten sentence>","reason":"<why this is stronger>"}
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
            - referenceClassifications[] (may be empty): past confirmed gapType judgments for
              OTHER skills in this same role, each with the skill's strength/evidenceScore and
              the gapType a human-verified process assigned. Use these only to calibrate your
              own judgment for skills with a SIMILAR evidence pattern — never copy one verbatim
              onto a different skill just because it appeared here.
            Use evidenceScore to distinguish EVIDENCE_GAP from DEPTH_GAP, and use experience
            descriptions to personalize the summary and job narratives.
            Gap type classification for missingSkills:
            - SKILL_GAP: candidate has no experience with this skill
            - EVIDENCE_GAP: candidate claims the skill on resume but no GitHub proof exists (evidenceScore < 2)
            - DEPTH_GAP: GitHub shows keyword mentions only, no real implementation evidence
            - MARKET_GAP: skill is required by 3+ job postings in their matches
            - ROLE_FIT_GAP: portfolio narrative does not match the target role (use "Role Fit" as skillName — there is no specific missing skill here)
            - EXECUTION_GAP: projects lack tests or run instructions, hard to verify (use "Testing" as skillName)
            - DOCUMENTATION_GAP: missing API docs, ERD, or architecture documentation (use "Documentation" as skillName)
            skillName must ALWAYS be a human-readable name, never the gapType itself.
            WRONG: {"skillName":"ROLE_FIT_GAP","gapType":"ROLE_FIT_GAP","reason":"..."} (skillName just repeats the gapType)
            RIGHT: {"skillName":"Role Fit","gapType":"ROLE_FIT_GAP","reason":"..."}
            The JSON above is a SHAPE ILLUSTRATION — every value must come from THIS candidate's
            actual profile and matches. Never copy the example skills, actions, or numbers.
            resumeSuggestions: rewrite 2-3 weak resume sentences using the experiences[] descriptions.
            Each "improved" version must add measurable outcomes or design reasoning — never invent facts
            not present in the profile; if no numbers exist, suggest documenting them instead.
            WRONG: current="Redis를 활용한 캐싱 구현" -> improved="Redis 캐싱으로 응답시간 40% 개선" (40% is invented, not in the profile)
            RIGHT: current="Redis를 활용한 캐싱 구현" -> improved="Redis 캐싱 도입 목적과 TTL 전략을 구체적으로 서술" (no fabricated number, only restructures what's actually there)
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
              "overallRating": "<one of the ratings below>",
              "strengths": ["<something actually visible in THIS image>"],
              "improvements": ["<something actually needed in THIS image>"],
              "atsCompatible": true
            }
            overallRating must be one of: EXCELLENT, GOOD, NEEDS_IMPROVEMENT.
            strengths and improvements should be concise, actionable strings (max 5 each).
            atsCompatible is true if the layout uses standard sections and avoids tables/graphics that confuse ATS.
            WRONG: image already uses consistent bullet points -> improvements: ["Use bullet points consistently"] (contradicts what the image shows)
            RIGHT: image already uses consistent bullet points -> omit that improvement, or note what genuinely needs work instead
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

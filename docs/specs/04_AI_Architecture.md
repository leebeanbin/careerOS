# CareerOS AI Architecture v1.0

## 1. AI Role

AI should be used where language understanding and explanation are valuable.

AI should not be used as the primary database, search engine, scheduler, or source of truth.

## 2. AI Use Cases

### Resume Parsing

Input:

- Extracted PDF text
- Optional page layout metadata

Output:

- Structured resume JSON
- Skills
- Projects
- Experience
- Education
- Evidence

### GitHub Analysis

Input:

- Repository metadata
- README
- Dependency files
- Directory structure
- Selected source file summaries

Output:

- Project classification
- Technology stack
- Evidence
- Project quality signals

### Job Normalization

Input:

- Raw job title
- Raw description
- Company
- Source metadata

Output:

- Role category
- Required skills
- Preferred skills
- Experience level
- Employment type
- Remote type

### Match Explanation

Input:

- Deterministic score breakdown
- Candidate evidence
- Job requirements

Output:

- Human-readable explanation
- Missing skill explanation
- Suggested next action

### Advisor Report Generation

Input:

- Candidate Graph
- Match summary
- Market statistics
- Skill gap data

Output:

- Daily or weekly career advisor summary

## 3. Resume Analysis Pipeline

```text
PDF Upload
  -> Text Extraction
  -> Section Detection
  -> LLM Structured Extraction
  -> Validation
  -> Skill Taxonomy Mapping
  -> Evidence Generation
  -> Candidate Graph Update
```

## 4. PDF Strategy

MVP should prioritize text extraction over Vision LLM.

Recommended order:

1. Extract embedded text from PDF.
2. If extraction quality is low, run OCR.
3. If layout or design feedback is required, use Vision LLM later.

Vision LLM is useful for:

- Resume layout review.
- Visual hierarchy feedback.
- Design improvement suggestions.

Vision LLM is not required for:

- Skill extraction.
- Project extraction.
- Matching.

## 5. Structured Output Contract

Resume parser output must be schema-validated.

Example:

```json
{
  "contact": {
    "name": "string",
    "email": "string",
    "links": ["string"]
  },
  "skills": [
    {
      "name": "Spring Boot",
      "confidence": 0.94,
      "evidenceText": "Built REST API with Spring Boot"
    }
  ],
  "projects": [
    {
      "name": "Travel Mate",
      "description": "string",
      "skills": ["Spring Boot", "Redis"],
      "evidenceText": "string"
    }
  ],
  "experience": [],
  "education": []
}
```

## 6. GitHub Analysis Pipeline

```text
GitHub URL or OAuth
  -> Repository List
  -> Repository Filtering
  -> Metadata Collection
  -> README Extraction
  -> Dependency File Extraction
  -> Structure Analysis
  -> Skill Evidence Generation
  -> Candidate Graph Update
```

## 7. Repository Filtering

Do not analyze every repository deeply.

Priority signals:

- Recently updated.
- Has README.
- Has dependency files.
- Not forked.
- Has meaningful commits.
- Mentioned in resume.
- User pinned repository.

## 8. Dependency Files

Analyze:

- `build.gradle`
- `pom.xml`
- `package.json`
- `requirements.txt`
- `pyproject.toml`
- `go.mod`
- `Cargo.toml`
- `Dockerfile`
- `docker-compose.yml`
- `.github/workflows/*`

## 9. Evidence Model

AI output should create evidence, not just labels.

Evidence example:

```json
{
  "skill": "Redis",
  "source": "GITHUB",
  "repository": "travel-mate",
  "evidenceType": "DEPENDENCY_FILE",
  "evidencePath": "build.gradle",
  "confidence": 0.92
}
```

## 10. Matching AI Boundary

The match score should be deterministic.

AI can explain:

- Why this job is recommended.
- What is missing.
- What project or resume change would help.

AI should not invent:

- Skills not in evidence.
- Job requirements not in source.
- Probability of acceptance as a precise numeric claim.

## 11. Prompt Design Rules

All prompts must:

- Request JSON output.
- Include schema.
- Include confidence fields.
- Ask model to cite source text or source path.
- Forbid unsupported assumptions.
- Allow unknown values.

## 12. Validation

Every AI result must pass:

- JSON schema validation.
- Skill taxonomy mapping.
- Confidence thresholding.
- Required field validation.
- Source evidence validation where possible.

Invalid outputs should be retried with stricter prompt or sent to fallback parser.

## 13. Cost Control

Strategies:

- Run resume analysis once per upload.
- Cache repository analysis by commit SHA.
- Cache job normalization by source job ID and content hash.
- Use smaller models for extraction.
- Use larger models only for advisor report generation if needed.
- Batch normalize jobs where provider supports it.

## 14. AI Provider Abstraction

`global/ai` contains the provider-facing interface (one adapter per provider):

```java
public interface AiStructuredExtractor {
    ResumeAnalysisResult analyzeResume(ResumeAnalysisRequest request);
    JobNormalizationResult normalizeJob(JobNormalizationRequest request);
    AdvisorReportResult generateAdvisorReport(AdvisorReportRequest request);
    GithubEvidenceResult extractGithubEvidence(GithubEvidenceRequest request);
    MatchExplanation explainMatch(MatchExplanationRequest request);
}
```

Domain-level wrappers in each domain delegate to `AiStructuredExtractor`:

```text
domain/resume/service/AiResumeExtractor.java       — calls aiStructuredExtractor.analyzeResume()
domain/job/service/AiJobNormalizer.java             — calls aiStructuredExtractor.normalizeJob()
domain/github/service/AiGithubEvidenceExtractor.java — calls aiStructuredExtractor.extractGithubEvidence()
domain/matching/service/MatchExplanationBuilder.java — calls aiStructuredExtractor.explainMatch()
domain/advisor/service/AdvisorReportGenerator.java   — calls aiStructuredExtractor.generateAdvisorReport()
```

This keeps domain code agnostic of the provider. `global/ai/AiStructuredExtractorImpl` handles retries, token tracking, `AiCallException`, and `AiCallHistory` persistence.

### AiCallException

`global/ai/AiCallException.java` — thrown after all retries are exhausted:

```java
public class AiCallException extends RuntimeException {
    private final AiFailureType failureType;
    private final String useCase;
    public AiCallException(AiFailureType failureType, String useCase, Throwable cause) { ... }
}
```

Callers (domain wrappers) catch `AiCallException` and execute the fallback path — they must never let it propagate to `GlobalExceptionHandler` unless there is no fallback. `GlobalExceptionHandler` has a dedicated handler that maps uncaught `AiCallException` to `AI_CALL_FAILED (502)`.

### RuleBasedAdvisorFallback

`domain/advisor/service/RuleBasedAdvisorFallback.java` — invoked when `AdvisorReportGenerator` fails AI call:

Rules:
```text
- newJobsFound = count active matches where status != STALE
- strongMatches = count matches where score > 70
  // NOTE: score > 70 sets Match.status = STRONG_MATCH and publishes StrongMatchFoundEvent (spec 02 §15).
  //       Both the status threshold and the event threshold are the same: score > 70.
- applyNow = count matches where score > 70 and job.applyUrl != null
- skillGaps = top 3 skills by marketDemand where candidateConfidence < 0.3
- summary = deterministic template based on strongMatches count and top role category
- nextActions = deterministic list based on skillGaps and graph completeness
```

Provider-specific code belongs in `global/ai/provider/`.

## 15. Advisor Tone

The advisor should be:

- Direct
- Practical
- Evidence-based
- Encouraging but not exaggerated
- Specific about next actions

Bad:

```text
You are amazing and can apply anywhere.
```

Good:

```text
You have strong backend evidence through Spring Boot and Redis projects.
For overseas junior backend roles, Docker and cloud deployment evidence are weak.
Add deployment evidence to one project before prioritizing global remote roles.
```

## 16. AI Workflow Details

### Resume Text Extraction Quality Gate

Before sending text to an LLM, calculate extraction quality.

Signals:

- Extracted character count.
- Ratio of alphabetic and Korean characters.
- Number of detected sections.
- Presence of contact links.
- Presence of obvious PDF artifacts.

Quality states:

```text
GOOD
LOW_TEXT
OCR_REQUIRED
FAILED
```

Rules:

- `GOOD`: proceed to structured extraction.
- `LOW_TEXT`: try OCR.
- `OCR_REQUIRED`: run OCR and retry.
- `FAILED`: mark resume analysis failed.

### Resume Section Detection

Expected sections:

```text
Contact
Summary
Education
Experience
Projects
Skills
Awards
Certifications
Activities
Links
```

Section detection can be heuristic first, AI-assisted second.

Heuristic examples:

- Headings in uppercase.
- Lines ending with colon.
- Common Korean headings such as "학력", "경력", "프로젝트", "기술 스택".
- Common English headings such as "Experience", "Projects", "Skills".

## 17. Prompt Contracts

### Resume Extraction Prompt Contract

System behavior:

```text
You extract structured resume data.
You must only use the provided text.
If a value is missing, return null or [].
Every skill must include evidenceText when possible.
Return valid JSON only.
```

Required output schema:

```json
{
  "contact": {
    "name": "string|null",
    "email": "string|null",
    "phone": "string|null",
    "links": ["string"]
  },
  "summary": "string|null",
  "education": [
    {
      "school": "string",
      "major": "string|null",
      "degree": "string|null",
      "startDate": "string|null",
      "endDate": "string|null"
    }
  ],
  "experience": [
    {
      "company": "string",
      "title": "string|null",
      "startDate": "string|null",
      "endDate": "string|null",
      "description": "string",
      "skills": ["string"]
    }
  ],
  "projects": [
    {
      "name": "string",
      "description": "string",
      "links": ["string"],
      "skills": ["string"],
      "evidenceText": "string"
    }
  ],
  "skills": [
    {
      "name": "string",
      "category": "string|null",
      "confidence": 0.0,
      "evidenceText": "string|null"
    }
  ],
  "warnings": ["string"]
}
```

### Job Normalization Prompt Contract

System behavior:

```text
You normalize job postings into a common schema.
Use only the given job title and description.
Do not infer visa sponsorship unless explicitly stated.
Do not invent salary.
Return valid JSON only.
```

Required output schema:

```json
{
  "normalizedTitle": "string",
  "roleCategory": "BACKEND_ENGINEER",
  "roleConfidence": 0.0,
  "employmentType": "FULL_TIME|INTERNSHIP|CONTRACT|UNKNOWN",
  "remoteType": "REMOTE|HYBRID|ONSITE|UNKNOWN",
  "experienceLevel": "INTERN|JUNIOR|MID|SENIOR|UNKNOWN",
  "country": "string|null",
  "requiredSkills": [
    {
      "name": "string",
      "weight": 0.0,
      "evidenceText": "string"
    }
  ],
  "preferredSkills": [],
  "visaSponsorship": "YES|NO|UNKNOWN",
  "warnings": ["string"]
}
```

### Advisor Prompt Contract

The advisor receives already computed facts.

Input:

```json
{
  "candidateSummary": {},
  "topMatches": [],
  "skillGaps": [],
  "marketStats": [],
  "recentChanges": []
}
```

Rules:

- Use the facts.
- Do not invent jobs.
- Do not invent candidate experience.
- Mention uncertainty.
- Give prioritized actions.

Output:

```json
{
  "headline": "string",
  "summary": "string",
  "recommendedActions": [
    {
      "priority": "HIGH",
      "action": "string",
      "reason": "string",
      "relatedSkill": "string|null"
    }
  ],
  "warnings": ["string"]
}
```

## 18. Skill Normalization

AI may extract raw skill names. The system must map them to canonical taxonomy.

Examples:

```text
SpringBoot -> Spring Boot
Postgres -> PostgreSQL
k8s -> Kubernetes
JS -> JavaScript
```

Mapping order:

1. Exact canonical match.
2. Alias match.
3. Case-insensitive match.
4. Fuzzy match with threshold.
5. AI-assisted taxonomy suggestion.
6. Store as unclassified skill if still unknown.

Unclassified skills should not break analysis.

## 19. Hallucination Prevention

### Resume

For each extracted skill:

- Require evidence text if confidence >= 0.7.
- If no evidence text exists, downgrade confidence.
- If skill appears only in a generic skills list, evidence strength is weak.

### GitHub

For each extracted skill:

- Require repository reference.
- Prefer file-path evidence.
- Dependency file evidence is stronger than README-only evidence.

### Job

For each required skill:

- Require evidence text from job description.
- If inferred from role title only, mark as low confidence.

### Advisor

Advisor text must be generated from:

- Candidate Graph.
- Match results.
- Market statistics.
- Skill gaps.

Advisor should not call external sources directly.

## 20. Confidence Policy

Confidence thresholds:

```text
0.90 - 1.00: strong
0.70 - 0.89: usable
0.50 - 0.69: needs review
0.00 - 0.49: ignore for matching unless manually confirmed
```

Matching should primarily use skills above 0.7.

Advisor may mention 0.5-0.69 skills as uncertain.

## 21. Model Routing

Canonical model assignments:

| Use case | Model | Notes |
|---|---|---|
| Resume structured extraction | `gpt-4o-mini` | small/medium, JSON mode |
| GitHub evidence extraction | `gpt-4o-mini` | per-repo, high volume |
| Job normalization | `gpt-4o-mini` | high volume, batch |
| Match explanation | `gpt-4o-mini` | deterministic template preferred |
| Advisor summary | `gpt-4o` (or equivalent) | context-rich, user-visible |
| Candidate/job embedding | `text-embedding-3-small` | 1536 dims, cosine similarity |
| Vision resume review | vision model | Phase 2 only |

Embedding fields:
- **Candidate**: role summary + skills (name + confidence) + projects + experience summary + preferences
- **Job**: title + role category + description summary + required skills + preferred skills
- Do NOT include PII (email, phone, name) in embeddings.

Use the smallest model that produces acceptable quality. Upgrade only when output quality is measurably insufficient.

### AI Structured Output Mode

Prefer provider **structured output mode** (JSON schema enforcement at the API level) over string-slicing or regex extraction. This eliminates the `INVALID_JSON` failure class entirely for supported providers.

For providers that do not support structured output mode, use system prompt JSON instruction + response post-processing with type coercion:

```java
// Type coercion guard — AI may return "0.9" (string) instead of 0.9 (float)
double confidence = switch (node.getNodeType()) {
    case NUMBER -> node.asDouble();
    case STRING -> Double.parseDouble(node.asText());
    default -> throw new AiCallException(AiFailureType.SCHEMA_VALIDATION_FAILED, useCase, null);
};
```

Validate and coerce all numeric fields before passing result to domain logic.

## 22. AI Failure Handling

Failure types:

```text
TIMEOUT
RATE_LIMIT
INVALID_JSON
SCHEMA_VALIDATION_FAILED
LOW_CONFIDENCE
PROVIDER_ERROR
```

Handling:

- TIMEOUT: retry with backoff.
- RATE_LIMIT: retry after reset.
- INVALID_JSON: retry with stricter JSON instruction.
- SCHEMA_VALIDATION_FAILED: retry once, then fail with details.
- LOW_CONFIDENCE: store needs-review state.
- PROVIDER_ERROR: retry or fallback provider if configured.

## 23. AI Evaluation Dataset

Maintain internal fixtures:

- Korean junior backend resume.
- English resume.
- Sparse student resume.
- GitHub-heavy resume.
- Noisy PDF extraction.
- Backend job posting.
- Frontend job posting.
- Remote overseas job posting.
- Internship posting.

Evaluation metrics:

- Skill precision.
- Skill recall.
- Invalid JSON rate.
- Normalization accuracy.
- Role classification accuracy.
- Advisor factuality.

## 24. AI Test Cases

### Resume Parser

- Should extract skills from project descriptions.
- Should not extract skills that are absent.
- Should return empty arrays for missing sections.
- Should keep dates nullable.
- Should preserve links.

### GitHub Analyzer

- Should detect Spring Boot from build.gradle.
- Should detect Docker from Dockerfile.
- Should detect CI/CD from GitHub workflows.
- Should not infer Kubernetes from Docker alone.

### Job Normalizer

- Should classify "Server Engineer" as Backend Engineer.
- Should classify "React Developer" as Frontend Engineer.
- Should identify internship when explicitly stated.
- Should keep visa sponsorship unknown when absent.

### Advisor

- Should produce concrete next actions.
- Should cite missing skill reason.
- Should avoid exact acceptance probability.
- Should avoid unsupported praise.

# CareerOS Backend Class Blueprint v1.0

This document defines concrete classes to create during implementation.

It follows the `openFinance` backend style:

```text
Controller -> Service interface -> ServiceImpl -> Repository port -> Adapter/Spring Data repository
```

## 1. Global Classes

### global.common

```text
ApiResponse<T>
CursorResponse<T>
CursorRequest
CursorEncoder     — base64-url encode/decode for stable cursor values (see spec 03 §6)
```

### global.exception

```text
DomainException          — carries ErrorCode + optional detailMessage
ErrorCode                — enum with (code, message, HttpStatus)
GlobalExceptionHandler   — @RestControllerAdvice, handles 9 exception types (DomainException, MethodArgumentNotValidException, HttpMessageNotReadableException, MethodArgumentTypeMismatchException, AccessDeniedException, NoResourceFoundException, MaxUploadSizeExceededException, AiCallException, Exception)
```

See `docs/specs/16_Security_And_JWT_Spec.md` sections 3 and 5 for full implementation patterns.

### global.security

```text
SecurityConfig                   — STATELESS, permitAll for auth/**, IP-restrict internal/**
JwtTokenProvider                 — HS256, subject=userId, 1h lifetime
JwtAuthenticationFilter          — signature check → Redis whitelist → MDC setup → UserContext
TokenProvider                    — interface
RedisTokenRepository             — access token (1h) + refresh token (7d) whitelist
UserContext                      — ThreadLocal<Long>, must be cleared in finally block
CurrentUser                      — @Target(PARAMETER) annotation for controller method args
CurrentUserArgumentResolver      — resolves @CurrentUser Long userId from UserContext
SecurityTestSupport              — test helper: withUser(Long userId) RequestPostProcessor for @WebMvcTest slices
```

See `docs/specs/16_Security_And_JWT_Spec.md` sections 1 and 2 for full JWT strategy.

### global.lock

```text
DistributedLock
DistributedLockAspect
LockManager
RedisLockManager
```

### global.ai

```text
AiStructuredExtractor          — interface: analyzeResume / normalizeJob / generateAdvisorReport / extractGithubEvidence / explainMatch
AiStructuredExtractorImpl      — handles retry, AiCallHistory persistence, AiCallException
AiProvider
AiProviderProperties
AiClient
OpenAiCompatibleAiClient
ClaudeAiClient
AiJsonParser                   — JSON parse + type coercion (number fields may arrive as strings)
AiCallException                — thrown after max retries; has AiFailureType + useCase fields
AiFailureType                  — enum: TIMEOUT, RATE_LIMIT, INVALID_JSON, SCHEMA_VALIDATION_FAILED, LOW_CONFIDENCE, PROVIDER_ERROR
AiFallbackPolicy
```

Domain-level AI wrappers (thin delegates to `AiStructuredExtractor`):

```text
domain/resume/service/AiResumeExtractor.java            — calls analyzeResume()
domain/job/service/AiJobNormalizer.java                 — calls normalizeJob()
domain/github/service/AiGithubEvidenceExtractor.java    — calls extractGithubEvidence()
domain/matching/service/MatchExplanationBuilder.java    — calls explainMatch() (optional AI enhancement)
domain/advisor/service/AdvisorReportGenerator.java      — calls generateAdvisorReport()
domain/advisor/service/RuleBasedAdvisorFallback.java    — deterministic fallback when AdvisorReportGenerator fails
```

See `docs/specs/04_AI_Architecture.md` section 14 for the full interface contract and `RuleBasedAdvisorFallback` rules.

### global.storage

```text
FileStorage
StoredFile
LocalFileStorage
S3FileStorage
```

### global.aop

```text
LoggingAspect
```

`LoggingAspect` applies `@Around` to `com.careeros.domain.*.service.*ServiceImpl`.

Logs: method entry (TRACE/DEBUG), method exit with elapsed ms (DEBUG), exceptions with errorCode (ERROR).

Does not log method arguments. Does not apply to repositories, event listeners, or DataInitializer.

See `docs/specs/15_Observability_And_Logging_Spec.md` section 4 and 12 for full rules.

### global.config

```text
WebConfig.java          - CORS configuration; registers CurrentUserArgumentResolver via addArgumentResolvers()
MongoConfig.java        - MongoDB client bean, codec registry, and multi-template setup
RedisConfig.java        - Redis client, RedisTemplate<String, Object>, StringRedisTemplate, ObjectMapper
AsyncConfig.java        - @EnableAsync; configures ThreadPoolTaskExecutor for @TransactionalEventListener methods (avoids blocking the main transaction thread)
JacksonConfig.java      - ObjectMapper bean: JavaTimeModule for LocalDateTime serialization, WRITE_DATES_AS_TIMESTAMPS=false
DataInitializer.java    - Seed data on startup: SkillTaxonomy, RoleTaxonomy, JobSourceConfig
```

### ErrorCode pattern

ErrorCode follows the exact `openFinance` enum structure:

```java
public enum ErrorCode {
    SUCCESS("S000", "요청이 성공적으로 처리되었습니다.", HttpStatus.OK),
    // Common
    INVALID_REQUEST("E001", "요청값이 올바르지 않습니다.", HttpStatus.BAD_REQUEST),
    UNAUTHORIZED("E002", "인증이 필요합니다.", HttpStatus.UNAUTHORIZED),
    FORBIDDEN("E003", "접근 권한이 없습니다.", HttpStatus.FORBIDDEN),
    RESOURCE_NOT_FOUND("E004", "요청한 리소스를 찾을 수 없습니다.", HttpStatus.NOT_FOUND),
    INTERNAL_SERVER_ERROR("E999", "서버 내부 오류입니다.", HttpStatus.INTERNAL_SERVER_ERROR),
    EXTERNAL_API_FAILED("E502", "외부 API 호출에 실패했습니다.", HttpStatus.BAD_GATEWAY),
    // Candidate & Resume
    CANDIDATE_NOT_FOUND("C001", "후보자 정보를 찾을 수 없습니다.", HttpStatus.NOT_FOUND),
    RESUME_NOT_FOUND("C002", "이력서를 찾을 수 없습니다.", HttpStatus.NOT_FOUND),
    INVALID_RESUME_STATUS("C003", "이력서 상태가 올바르지 않습니다.", HttpStatus.UNPROCESSABLE_ENTITY),
    INVALID_RESUME_FORMAT("C004", "PDF 형식의 파일만 업로드할 수 있습니다.", HttpStatus.BAD_REQUEST),
    RESUME_TOO_LARGE("C005", "이력서 파일 크기는 10MB를 초과할 수 없습니다.", HttpStatus.BAD_REQUEST),
    RESUME_ANALYSIS_FAILED("C008", "이력서 분석에 실패했습니다.", HttpStatus.UNPROCESSABLE_ENTITY),
    FILE_STORAGE_FAILED("C006", "파일 저장에 실패했습니다.", HttpStatus.INTERNAL_SERVER_ERROR),
    CANDIDATE_GRAPH_SOURCE_REQUIRED("C007", "활성 이력서 또는 GitHub 연결이 필요합니다.", HttpStatus.UNPROCESSABLE_ENTITY),
    // GitHub
    GITHUB_NOT_CONNECTED("G001", "GitHub 연결이 되어 있지 않습니다.", HttpStatus.NOT_FOUND),
    GITHUB_SYNC_NOT_FOUND("G002", "GitHub 동기화 정보를 찾을 수 없습니다.", HttpStatus.NOT_FOUND),
    GITHUB_SYNC_FAILED("G003", "GitHub 동기화에 실패했습니다.", HttpStatus.UNPROCESSABLE_ENTITY),
    // Job
    JOB_NOT_FOUND("J001", "공고를 찾을 수 없습니다.", HttpStatus.NOT_FOUND),
    JOB_SOURCE_NOT_SUPPORTED("J002", "지원하지 않는 공고 소스입니다.", HttpStatus.BAD_REQUEST),
    JOB_COLLECTION_FAILED("J003", "공고 수집에 실패했습니다.", HttpStatus.BAD_GATEWAY),
    JOB_NORMALIZATION_FAILED("J004", "공고 정규화에 실패했습니다.", HttpStatus.UNPROCESSABLE_ENTITY),
    // Match
    MATCH_NOT_FOUND("M001", "매칭 결과를 찾을 수 없습니다.", HttpStatus.NOT_FOUND),
    CANDIDATE_GRAPH_NOT_READY("M002", "프로필 분석이 완료되지 않았습니다.", HttpStatus.UNPROCESSABLE_ENTITY),
    MATCH_CALCULATION_FAILED("M003", "매칭 계산에 실패했습니다.", HttpStatus.UNPROCESSABLE_ENTITY),
    // Advisor
    ADVISOR_REPORT_NOT_FOUND("A001", "어드바이저 리포트를 찾을 수 없습니다.", HttpStatus.NOT_FOUND),
    ADVISOR_REPORT_GENERATION_FAILED("A002", "어드바이저 리포트 생성에 실패했습니다.", HttpStatus.UNPROCESSABLE_ENTITY),
    // System
    REDIS_SYNC_ERROR("SYS001", "Redis 캐시 동기화에 실패했습니다.", HttpStatus.INTERNAL_SERVER_ERROR),
    AI_CALL_FAILED("SYS002", "AI 호출에 실패했습니다.", HttpStatus.BAD_GATEWAY),
    SOURCE_RATE_LIMITED("SYS003", "외부 소스 요청이 제한되었습니다.", HttpStatus.TOO_MANY_REQUESTS);

    private final String code;
    private final String message;
    private final HttpStatus httpStatus;
    // constructor and getters follow openFinance pattern exactly
}
```

### Repository port convention

Every repository port interface must define `getByIdOrThrow()`:

```java
// Pattern from openFinance ExpenseRepository / BudgetRepository
public interface JobRepository {
    Optional<Job> findById(String id);
    Job save(Job job);
    Job getByIdOrThrow(String id);  // throws DomainException(JOB_NOT_FOUND)
}
```

RepositoryAdapters implement `getByIdOrThrow` by calling `findById(...).orElseThrow(...)`.

## 2. auth Domain

JWT-based authentication. Lives under `domain/auth/` or `global/security/` depending on scope.
Controllers that only delegate to UserService and TokenProvider can live in `global/security`.

```text
domain/auth/controller/AuthController.java
domain/auth/service/AuthService.java
domain/auth/service/AuthServiceImpl.java
domain/auth/dto/AuthDto.java
  — inner classes: SignupRequest, SignupResponse(userId,email,name),
    LoginRequest, LoginResponse(userId,name,accessToken),
    TokenResponse(accessToken)   ← reissue response
```

Key service methods:

```java
AuthDto.SignupResponse signup(AuthDto.SignupRequest request);
AuthDto.LoginResponse login(AuthDto.LoginRequest request, HttpServletResponse response);
AuthDto.TokenResponse reissue(String refreshToken, HttpServletResponse response);
void logout(Long userId, HttpServletResponse response);
```

Endpoints:

```text
POST /api/v1/auth/signup
POST /api/v1/auth/login
POST /api/v1/auth/reissue
POST /api/v1/auth/logout
```

Token delivery: `accessToken` via response body, `refreshToken` via `HttpOnly` cookie.

## 3. user Domain

```text
domain/user/controller/UserController.java
domain/user/service/UserService.java
domain/user/service/UserServiceImpl.java
domain/user/repository/UserRepository.java
domain/user/repository/UserRepositoryAdapter.java
domain/user/repository/JpaUserRepository.java
domain/user/entity/User.java
domain/user/entity/UserStatus.java
domain/user/dto/UserDto.java
  — inner classes: ProfileResponse(userId,email,name,status,createdAt),
    UpdateRequest(name), UpdateResponse(userId,name)
domain/user/event/UserCreatedEvent.java
domain/user/event/UserUpdatedEvent.java
domain/user/event/UserDeactivatedEvent.java
```

Key service methods:

```java
UserDto.ProfileResponse getMe(Long userId);
UserDto.UpdateResponse updateMe(Long userId, UserDto.UpdateRequest request);
void deleteMe(Long userId);
```

Primary APIs:

```text
GET /api/v1/users/me
PATCH /api/v1/users/me
DELETE /api/v1/users/me
```

> NOTE: User signup is handled by `domain/auth/controller/AuthController` at `POST /api/v1/auth/signup`, not by `UserController`.
> `AuthServiceImpl` creates the `User` entity internally and delegates to `UserService`.
> Do not add a `/api/v1/users/signup` endpoint.

## 4. resume Domain

```text
domain/resume/controller/ResumeController.java
domain/resume/service/ResumeService.java
domain/resume/service/ResumeServiceImpl.java
domain/resume/service/ResumeAnalysisService.java
domain/resume/service/ResumeAnalysisServiceImpl.java
domain/resume/service/PdfTextExtractor.java        — extracts plain text from PDF file key
domain/resume/service/OcrTextExtractor.java        — OCR fallback when PDF text extraction yields empty/insufficient text
domain/resume/service/ResumeAnalysisValidator.java — validates AI-extracted ResumeAnalysisResult schema and confidence
domain/resume/repository/ResumeRepository.java
domain/resume/repository/MongoResumeRepository.java
domain/resume/entity/Resume.java
domain/resume/entity/ResumeStatus.java
domain/resume/entity/ResumeAnalysisResult.java
domain/resume/dto/ResumeDto.java
  — inner classes: UploadResponse(resumeId,status,analysisQueued),
    ListResponse(items),
    ListItem(resumeId,fileName,status,active,createdAt),
    DetailResponse(resumeId,fileName,status,active,fileSizeBytes,updatedAt),
    AnalysisResponse(resumeId,status,contact,skills,projects,experience,education,warnings),
    SetActiveResponse(resumeId,active)
domain/resume/event/ResumeUploadedEvent.java
domain/resume/event/ResumeAnalysisStartedEvent.java
domain/resume/event/ResumeAnalyzedEvent.java
domain/resume/event/ResumeAnalysisFailedEvent.java
domain/resume/event/ResumeActivatedEvent.java
domain/resume/event/ResumeEventListener.java
```

Key service methods:

```java
ResumeDto.UploadResponse uploadResume(Long userId, MultipartFile file);
ResumeDto.ListResponse list(Long userId);                               // GET /api/v1/resumes
ResumeDto.AnalysisResponse getAnalysis(Long userId, String resumeId);  // GET /api/v1/resumes/{resumeId}/analysis
void deleteResume(Long userId, String resumeId);
ResumeDto.SetActiveResponse setActive(Long userId, String resumeId);   // PATCH /api/v1/resumes/{resumeId}/active
```

Implementation notes:

- `ResumeServiceImpl.uploadResume` stores the file, saves `Resume`, publishes `ResumeUploadedEvent`.
- `ResumeEventListener` queues analysis after commit.
- `ResumeAnalysisServiceImpl` extracts text, calls AI extractor, validates result, publishes `ResumeAnalyzedEvent`.

## 5. candidate Domain

```text
domain/candidate/controller/CandidateController.java
domain/candidate/service/CandidateService.java
domain/candidate/service/CandidateServiceImpl.java
domain/candidate/service/CandidateGraphBuilder.java
domain/candidate/service/SkillProfileBuilder.java
domain/candidate/service/ProjectProfileBuilder.java
domain/candidate/service/RoleFitClassifier.java
domain/candidate/repository/CandidateGraphRepository.java
domain/candidate/repository/MongoCandidateGraphRepository.java
domain/candidate/repository/CandidatePreferenceRepository.java
domain/candidate/repository/MongoCandidatePreferenceRepository.java
domain/candidate/entity/CandidateGraph.java
domain/candidate/entity/CandidateSkill.java
domain/candidate/entity/CandidateProject.java
domain/candidate/entity/SkillEvidence.java
domain/candidate/entity/EvidenceSet.java
domain/candidate/entity/SkillProfile.java
domain/candidate/entity/ProjectProfile.java
domain/candidate/entity/RoleFitProfile.java
domain/candidate/entity/CandidatePreference.java
domain/candidate/dto/CandidateDto.java
  — inner classes: GraphResponse(candidateGraphId,version,status,skills,projects,preferences),
    PreferenceRequest(countries,employmentTypes,remoteTypes,roleCategories),
    PreferenceResponse(countries,employmentTypes,remoteTypes,roleCategories,updatedAt)
domain/candidate/event/CandidateGraphUpdatedEvent.java
domain/candidate/event/CandidateEventListener.java
```

Key service methods:

```java
CandidateDto.GraphResponse getGraph(Long userId);
CandidateDto.PreferenceResponse updatePreferences(Long userId, CandidateDto.PreferenceRequest request);
CandidateGraph rebuildGraph(Long userId, CandidateGraphBuildCommand command);
```

## 6. github Domain

```text
domain/github/controller/GithubController.java
domain/github/service/GithubService.java
domain/github/service/GithubServiceImpl.java
domain/github/service/GithubAnalysisService.java
domain/github/service/GithubAnalysisServiceImpl.java
domain/github/repository/GithubProfileRepository.java
domain/github/repository/GithubRepositoryAnalysisRepository.java
domain/github/repository/GithubSyncStatusRepository.java
domain/github/repository/MongoGithubProfileRepository.java
domain/github/repository/MongoGithubRepositoryAnalysisRepository.java
domain/github/repository/MongoGithubSyncStatusRepository.java
domain/github/entity/GithubProfile.java
domain/github/entity/GithubRepositoryAnalysis.java
domain/github/entity/GithubSyncStatus.java    — tracks per-sync lifecycle (syncId, userId, status[QUEUED|IN_PROGRESS|COMPLETED|FAILED], startedAt, completedAt, analyzedCount, skippedCount, failedCount, excludedCount, errorMessage)
domain/github/dto/GithubDto.java
  — inner classes: ConnectRequest(mode,code,username), ConnectResponse(githubProfileId,username,connectedByOAuth),
    SyncResponse(syncId,status), SyncStatusResponse(syncId,status,analyzedCount,skippedCount,failedCount,excludedCount,startedAt,completedAt),
    RepositoryItem(repositoryId,name,fullName,included,analysisStatus,skills)
domain/github/event/GithubConnectedEvent.java
domain/github/event/GithubDisconnectedEvent.java
domain/github/event/GithubSyncStartedEvent.java
domain/github/event/GithubSyncedEvent.java
domain/github/event/GithubSyncFailedEvent.java
domain/github/event/GithubEventListener.java
```

Filter and analyzer classes (injected into `GithubServiceImpl` / `GithubAnalysisServiceImpl`):

```text
domain/github/service/RepositoryFilter.java        — filters raw repository list by language, size, and fork status before analysis
domain/github/service/analyzer/DependencyAnalyzer.java
domain/github/service/analyzer/DockerAnalyzer.java
domain/github/service/analyzer/WorkflowAnalyzer.java
domain/github/service/analyzer/ReadmeAnalyzer.java
```

Each analyzer:

```java
public interface RepositoryFileAnalyzer {
    List<SkillEvidence> analyze(List<GithubRepositoryFile> files);
}
```

External adapter classes:

```text
domain/github/client/GithubClient.java
domain/github/client/GithubRestClient.java
domain/github/client/GithubRepositoryFile.java
domain/github/client/RepositorySnapshot.java
```

Key service methods:

```java
GithubDto.ConnectResponse connectByOAuth(Long userId, String code);
GithubDto.ConnectResponse connectByUsername(Long userId, String username);
void disconnect(Long userId);                              // DELETE /api/v1/github
GithubDto.SyncStatusResponse getSyncStatus(String syncId, Long userId);  // GET /api/v1/github/sync/{syncId}
```

GitHub OAuth callback flow:

```text
POST /api/v1/github/connect  { "mode": "OAUTH", "code": "github_oauth_code" }
  -> GithubService.connectByOAuth(userId, code)
     -> githubClient.exchangeCodeForToken(code)   — calls GitHub /login/oauth/access_token
     -> githubClient.fetchUserProfile(token)       — calls GitHub /user
     -> Encrypt token with AES-256 key
     -> Save GithubProfile(userId, username, encryptedToken, connectedByOAuth=true)
     -> Publish GithubConnectedEvent
     -> Return GithubDto.ConnectResponse

POST /api/v1/github/connect  { "mode": "PUBLIC_USERNAME", "username": "octocat" }
  -> skip token exchange, set connectedByOAuth=false, encryptedToken=null
```

## 7. job Domain

```text
domain/job/controller/JobController.java
domain/job/service/JobService.java
domain/job/service/JobServiceImpl.java
domain/job/service/JobNormalizer.java
domain/job/service/JobNormalizationValidator.java
domain/job/service/AiJobNormalizer.java
domain/job/repository/JobRepository.java
domain/job/repository/RawJobRepository.java
domain/job/repository/MongoJobRepository.java           - Spring Data base
domain/job/repository/MongoJobRepositoryCustom.java     - custom Atlas Search methods (interface)
domain/job/repository/MongoJobRepositoryCustomImpl.java - Atlas Search query implementation
domain/job/repository/MongoRawJobRepository.java
domain/job/entity/Job.java
domain/job/entity/RawJob.java
domain/job/entity/JobStatus.java
domain/job/entity/EmploymentType.java
domain/job/entity/RemoteType.java
domain/job/entity/ExperienceLevel.java
domain/job/entity/RoleCategory.java
domain/job/dto/JobDto.java
  — inner classes: SearchItem(jobId,title,companyName,country,remoteType,employmentType,source,matchScore,hasApplyLink,postedAt),
    DetailResponse(jobId,title,company,description,requiredSkills,preferredSkills,country,remoteType,employmentType,experienceLevel,roleCategory,source,applyUrl,match),
    ApplyClickResponse(jobId,applyUrl),
    SaveResponse(jobId,savedAt),
    SavedItem(jobId,title,companyName,savedAt)
  — split files when >5 inner classes: JobSearchDto (search/list), JobAdminDto (admin/collector fields)
domain/job/event/JobCollectionStartedEvent.java
domain/job/event/RawJobCollectedEvent.java
domain/job/event/JobNormalizedEvent.java
domain/job/event/JobCollectionFailedEvent.java
domain/job/event/JobExpiredEvent.java
domain/job/event/ApplyClickedEvent.java
domain/job/event/JobSavedEvent.java
domain/job/event/JobUnsavedEvent.java
domain/job/event/JobEventListener.java
domain/job/repository/ApplyClickRepository.java
domain/job/repository/MongoApplyClickRepository.java
domain/job/repository/SavedJobRepository.java
domain/job/repository/MongoSavedJobRepository.java
domain/job/entity/ApplyClick.java
domain/job/entity/SavedJob.java
```

`MongoJobRepositoryCustom` mirrors the `MongoExpenseRepositoryCustom` pattern from openFinance:

```java
public interface MongoJobRepositoryCustom {
    Page<Job> searchByFilters(JobSearchQuery query, Pageable pageable);
    List<Job> findByVectorEmbeddingNearest(float[] vector, int topK);
    List<Job> findByAtlasSearch(String keyword, List<String> skills, int limit);
}
```

Key service methods:

```java
CursorResponse<JobDto.SearchItem> searchJobs(JobSearchQuery query, String cursor);  // GET /api/v1/jobs
JobDto.DetailResponse getJob(String jobId, Long userId);                             // GET /api/v1/jobs/{jobId}
JobDto.ApplyClickResponse recordApplyClick(String jobId, Long userId);               // POST /api/v1/jobs/{jobId}/apply-click
JobDto.SaveResponse saveJob(Long userId, String jobId);                              // POST /api/v1/jobs/{jobId}/save
void unsaveJob(Long userId, String jobId);                                           // DELETE /api/v1/jobs/{jobId}/save
CursorResponse<JobDto.SavedItem> getSavedJobs(Long userId, String cursor);           // GET /api/v1/jobs/saved
void expireStaleJobs();                                                              // called by JobExpiryScheduler
```

## 8. collector Domain

```text
domain/collector/scheduler/JobCollectionScheduler.java
domain/collector/service/JobCollectionService.java
domain/collector/service/JobCollectionServiceImpl.java
domain/collector/service/JobCollector.java
domain/collector/service/GreenhouseCollector.java
domain/collector/service/LeverCollector.java
domain/collector/service/AshbyCollector.java
domain/collector/service/SaraminCollector.java
domain/collector/repository/CollectionRunRepository.java
domain/collector/repository/MongoCollectionRunRepository.java
domain/collector/entity/CollectionRun.java
domain/collector/entity/JobSource.java
domain/collector/dto/CollectorDto.java
  — inner classes: RunRequest(source,force), RunResponse(runId,source,status)
```

Collector pattern mirrors `openFinance` SMS parser strategy:

```java
public interface JobCollector {
    JobSource source();
    boolean supports(JobSource source);
    CollectionResult collect(JobCollectionRequest request);
}
```

## 9. matching Domain

```text
domain/matching/controller/MatchController.java
domain/matching/service/MatchService.java
domain/matching/service/MatchServiceImpl.java
domain/matching/service/MatchCalculator.java
domain/matching/service/SkillMatchScorer.java
domain/matching/service/EvidenceMatchScorer.java
domain/matching/service/RoleFitScorer.java
domain/matching/service/PreferenceMatchScorer.java
domain/matching/service/FreshnessScorer.java
domain/matching/service/MatchExplanationBuilder.java
domain/matching/repository/MatchRepository.java
domain/matching/repository/MongoMatchRepository.java
domain/matching/repository/RedisMatchCacheRepository.java
domain/matching/entity/Match.java
domain/matching/entity/MatchScore.java
domain/matching/entity/ScoreBreakdown.java
domain/matching/entity/SkillScore.java
domain/matching/entity/EvidenceScore.java
domain/matching/entity/RoleScore.java
domain/matching/entity/PreferenceScore.java
domain/matching/entity/FreshnessScore.java
domain/matching/entity/SkillGap.java
domain/matching/entity/MatchStatus.java
domain/matching/dto/MatchDto.java
  — inner classes: ListItem(matchId,jobId,score,status,calculatedAt), DetailResponse(matchId,jobId,score,status,scoreBreakdown,matchedSkills,missingSkills,explanation,stale), ScoreBreakdownDto(skill,evidence,role,preference,freshness)
domain/matching/event/MatchCalculationStartedEvent.java
domain/matching/event/MatchCalculatedEvent.java
domain/matching/event/StrongMatchFoundEvent.java
domain/matching/event/MatchEventListener.java
```

`RedisMatchCacheRepository`: key `match:user:{userId}:top`, TTL 30m.
Stores top-N match list per user. Read before MongoDB query; write after recalculation.
**Never call inside `@Transactional`** — only in `@TransactionalEventListener(AFTER_COMMIT)`.
Invalidate on `CandidateGraphUpdatedEvent` or `JobExpiredEvent`.

`MatchStatus` enum values: `STALE` (initial/recalculate-needed), `CALCULATED` (score ≤ 70), `STRONG_MATCH` (score > 70), `FAILED` (calculation error).

## 10. advisor Domain

```text
domain/advisor/controller/AdvisorController.java
domain/advisor/service/AdvisorService.java
domain/advisor/service/AdvisorServiceImpl.java
domain/advisor/service/AdvisorReportGenerator.java
domain/advisor/service/AdvisorReportValidator.java — validates AI-generated AdvisorReportResult schema and required fields
domain/advisor/service/RuleBasedAdvisorFallback.java
domain/advisor/service/SkillGapAnalyzer.java
domain/advisor/service/MarketStatsService.java
domain/advisor/service/MarketTrendAnalyzer.java
domain/advisor/repository/AdvisorReportRepository.java
domain/advisor/repository/MongoAdvisorReportRepository.java
domain/advisor/repository/RedisAdvisorCacheRepository.java
domain/advisor/entity/AdvisorReport.java
domain/advisor/entity/AdvisorRecommendation.java
domain/advisor/entity/MarketInsight.java
domain/advisor/entity/SkillGapResult.java
domain/advisor/entity/MarketStats.java
domain/advisor/entity/NextAction.java
domain/advisor/dto/AdvisorDto.java
  — inner classes: DashboardResponse(candidateGraphStatus,headline,summary,newJobsFound,strongMatches,applyNow,topRecommendations,skillGaps,nextActions),
    ReportResponse(reportId,status), ReportSummary(reportId,status,generatedAt,candidateGraphVersion,reportType,stale),
    ReportDetailResponse(reportId,status,generatedAt,candidateGraphVersion,summary,skillGaps,nextActions,marketInsights,topRecommendations,newJobsFound,strongMatches,applyNow)
domain/advisor/event/AdvisorReportRequestedEvent.java
domain/advisor/event/AdvisorReportGeneratedEvent.java
domain/advisor/event/AdvisorEventListener.java
```

Key service methods:

```java
AdvisorDto.ReportResponse generateReport(Long userId);
AdvisorDto.DashboardResponse getDashboard(Long userId);
CursorResponse<AdvisorDto.ReportSummary> listReports(Long userId, String cursor);  // GET /api/v1/advisor/reports
AdvisorDto.ReportDetailResponse getReportDetail(String reportId, Long userId);      // GET /api/v1/advisor/reports/{reportId}
```

`AdvisorReport` status values: `QUEUED` (initial, async pending), `IN_PROGRESS` (worker running), `COMPLETED` (success), `FAILED` (AI + fallback both failed).

`RedisAdvisorCacheRepository` mirrors `RedisBudgetCacheRepository` from openFinance:

```java
// key pattern: advisor:user:{userId}:dashboard
// TTL: 1 hour
// Operations: get, put, invalidate
// Event listener calls invalidate on CandidateGraphUpdatedEvent and MatchCalculatedEvent
```

## 11. taxonomy Domain

```text
domain/taxonomy/controller/TaxonomyController.java
domain/taxonomy/service/TaxonomyService.java
domain/taxonomy/service/TaxonomyServiceImpl.java
domain/taxonomy/repository/SkillTaxonomyRepository.java
domain/taxonomy/repository/RoleTaxonomyRepository.java
domain/taxonomy/repository/MongoSkillTaxonomyRepository.java
domain/taxonomy/repository/MongoRoleTaxonomyRepository.java
domain/taxonomy/entity/SkillTaxonomy.java
domain/taxonomy/entity/RoleTaxonomy.java
domain/taxonomy/dto/TaxonomyDto.java
  — inner classes: SkillItem(skillId,name,category), RoleCategoryItem(roleCategoryId,name)
```

## 12. audit Domain

```text
domain/audit/entity/ActivityLog.java
domain/audit/entity/AiCallHistory.java          — MongoDB document: useCase, model, tokensUsed, durationMs, failureType, createdAt
domain/audit/entity/JobCollectionHistory.java
domain/audit/repository/ActivityLogRepository.java
domain/audit/repository/MongoActivityLogRepository.java
domain/audit/repository/AiCallHistoryRepository.java         — port interface; used by AiStructuredExtractorImpl for persistence
domain/audit/repository/MongoAiCallHistoryRepository.java    — Spring Data MongoDB adapter
domain/audit/repository/JobCollectionHistoryRepository.java
domain/audit/repository/MongoJobCollectionHistoryRepository.java
domain/audit/service/AuditService.java
domain/audit/service/AuditServiceImpl.java
domain/audit/event/AuditEventListener.java
```

Audit listener rules:

- Never throw exceptions to caller.
- Always catch and log.
- Do not break primary user flow.

## 13. notification Domain

Minimal domain for delivering career event notifications.

```text
domain/notification/entity/Notification.java
domain/notification/entity/NotificationType.java
domain/notification/repository/NotificationRepository.java
domain/notification/repository/MongoNotificationRepository.java
domain/notification/service/NotificationService.java
domain/notification/service/NotificationServiceImpl.java
domain/notification/event/NotificationCreatedEvent.java
domain/notification/event/NotificationEventListener.java
domain/notification/dto/NotificationDto.java
  — inner classes: NotificationItem(notificationId,type,message,metadata,read,createdAt),
    ListResponse(items,nextCursor,hasNext)
```

`NotificationType`:

```text
STRONG_MATCH_FOUND
RESUME_ANALYSIS_FAILED
GITHUB_SYNC_FAILED
WEEKLY_REPORT_READY
NEW_APPLY_NOW_RECOMMENDATION
```

`NotificationEventListener` handles `StrongMatchFoundEvent`, `ResumeAnalysisFailedEvent`, `GithubSyncFailedEvent`, `AdvisorReportGeneratedEvent`.

MVP: store in-app notifications only. Push/email in later phase.

Key service methods:

```java
Notification createNotification(Long userId, NotificationType type, String referenceId);
Notification createNotification(Long userId, NotificationType type);               // overload, referenceId=null
NotificationDto.ListResponse list(Long userId, CursorRequest cursor);              // GET /api/v1/notifications
void markRead(Long userId, String notificationId);                                 // PATCH /api/v1/notifications/{notificationId}/read
```

## 14. Worker Classes

Workers consume Redis queues and execute async use cases.

```text
domain/resume/worker/ResumeAnalysisWorker.java
domain/github/worker/GithubSyncWorker.java
domain/job/worker/JobNormalizationWorker.java
domain/matching/worker/MatchRecalculationWorker.java
domain/advisor/worker/AdvisorReportWorker.java
```

All workers follow the same pattern:

```java
@Component
@RequiredArgsConstructor
@Slf4j
public class ResumeAnalysisWorker {

    private final ResumeAnalysisService resumeAnalysisService;
    private final RedisQueueConsumer queueConsumer;

    @Scheduled(fixedDelay = 500)   // poll every 500ms
    public void poll() {
        ResumeAnalysisMessage msg = queueConsumer.pop("queue:resume-analysis", ResumeAnalysisMessage.class);
        if (msg == null) return;

        MDC.put("traceId", msg.traceId());
        MDC.put("userId", String.valueOf(msg.userId()));
        try {
            resumeAnalysisService.analyze(msg.userId(), msg.resumeId());
        } catch (Exception e) {
            log.error("ResumeAnalysisWorker failed - userId={} resumeId={}", msg.userId(), msg.resumeId(), e);
        } finally {
            MDC.clear();
        }
    }
}
```

### RedisQueueConsumer

```text
global/common/RedisQueueConsumer.java
```

Uses `RPOPLPUSH queue:{name} queue:{name}:processing` for at-least-once delivery, or simple `RPOP` for MVP.

MVP recommendation: use `RPOP` (simple) first. Upgrade to `RPOPLPUSH` with dead letter queue when reliability matters.

### Queue Message Format

All queue messages carry `traceId` for MDC restoration in workers:

```java
public record ResumeAnalysisMessage(String traceId, Long userId, String resumeId) {}
public record GithubSyncMessage(String traceId, Long userId, String syncId) {}  // syncId = GithubSyncStatus._id, created before enqueue
public record JobNormalizationMessage(String traceId, String rawJobId) {}
public record MatchRecalculationMessage(String traceId, Long userId, String jobId) {}
public record AdvisorReportMessage(String traceId, Long userId) {}
```

## 15. Test Class Blueprint

Test annotations to use per test type — see `docs/specs/03_Backend_Architecture.md` section 26 for full slice strategy.

```text
global/exception/GlobalExceptionHandlerTest.java        @WebMvcTest
global/security/JwtAuthenticationFilterTest.java        @ExtendWith(MockitoExtension)
global/lock/DistributedLockAspectTest.java              @SpringBootTest (needs Redis)

domain/resume/controller/ResumeControllerTest.java      @WebMvcTest
domain/resume/service/ResumeServiceTest.java            @ExtendWith(MockitoExtension)
domain/resume/service/ResumeAnalysisServiceTest.java    @ExtendWith(MockitoExtension)

domain/candidate/service/CandidateGraphBuilderTest.java @ExtendWith(MockitoExtension)
domain/candidate/entity/CandidateGraphTest.java         plain JUnit 5 (no Spring)

domain/github/service/GithubAnalysisServiceTest.java    @ExtendWith(MockitoExtension)
domain/github/client/GithubRestClientTest.java          @SpringBootTest + WireMock

domain/job/controller/JobControllerTest.java            @WebMvcTest
domain/job/service/JobNormalizerTest.java               plain JUnit 5
domain/job/repository/MongoJobRepositoryTest.java       @DataMongoTest + Testcontainers

domain/collector/service/JobCollectionServiceTest.java  @ExtendWith(MockitoExtension)
domain/collector/service/GreenhouseCollectorTest.java   @SpringBootTest + WireMock
domain/collector/service/LeverCollectorTest.java        @SpringBootTest + WireMock

domain/matching/service/MatchCalculatorTest.java        plain JUnit 5
domain/matching/service/SkillMatchScorerTest.java       plain JUnit 5
domain/matching/service/EvidenceMatchScorerTest.java    plain JUnit 5

domain/advisor/service/AdvisorServiceTest.java          @ExtendWith(MockitoExtension)
domain/advisor/service/SkillGapAnalyzerTest.java        plain JUnit 5
```

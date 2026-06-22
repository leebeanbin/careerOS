# CareerOS Implementation TODO

Single authoritative development checklist. Each item is one class, one endpoint, one test, or one infrastructure task.
Cross-references: spec 06 = Implementation Roadmap, spec 08 = Backend Class Blueprint, spec 10 = API Contract, spec 16 = Security & JWT.

---

## M0: Project Foundation

### Infrastructure & Configuration
- [x] Create Spring Boot 3.3.x project with `build.gradle` (Spring Web, Data JPA, Data MongoDB, Data Redis, Security, Validation, Actuator, Testcontainers, WireMock, jjwt, Apache PDFBox dependencies) (spec 06 §1)
- [x] Create `docker-compose.yml` for local MongoDB, Redis, and PostgreSQL (spec 06 §0)
- [x] Create `application.yml` base config with datasource, MongoDB, Redis, and JWT placeholders (spec 06 §1)
- [x] Create `application-local.yml` with `app.security.enabled=false` and `X-User-Id` fallback (spec 16 §8)
- [x] Create `application-prod.yml` with `app.security.enabled=true` and env-var references for secrets (spec 16 §8)
- [x] Create `application-test.yml` with `app.security.enabled=false` and Testcontainers overrides (spec 16 §7)

### Global Common
- [x] Implement `global/common/ApiResponse<T>` with `status`, `code`, `message`, `data`, `traceId` fields and `success()`/`error()` factory methods (spec 16 §1)
- [x] Implement `global/common/CursorResponse<T>` wrapper (spec 08 §1)
- [x] Implement `global/common/CursorRequest` request model (spec 08 §1)
- [x] Implement `global/common/CursorEncoder` utility — base64 encode/decode for stable cursor values (spec 06 §1)
- [x] Implement `global/common/RedisQueueConsumer` with `RPOP` for MVP (spec 08 §14)

### Global Exception
- [x] Implement `global/exception/ErrorCode` enum with all codes:
  - Base: S000 (SUCCESS), E001 (INVALID_REQUEST), E002 (UNAUTHORIZED), E003 (FORBIDDEN), E004 (RESOURCE_NOT_FOUND), E999 (INTERNAL_SERVER_ERROR)
  - Candidate & Resume: C001–C008 (CANDIDATE_NOT_FOUND, RESUME_NOT_FOUND, INVALID_RESUME_STATUS, INVALID_RESUME_FORMAT, RESUME_TOO_LARGE, FILE_STORAGE_FAILED, CANDIDATE_GRAPH_SOURCE_REQUIRED, RESUME_ANALYSIS_FAILED)
  - Job: J001–J004 (includes JOB_COLLECTION_FAILED, JOB_NORMALIZATION_FAILED)
  - Match: M001–M003 (includes MATCH_CALCULATION_FAILED)
  - GitHub: G001–G003 (GITHUB_NOT_CONNECTED, GITHUB_SYNC_NOT_FOUND, GITHUB_SYNC_FAILED)
  - Advisor: A001–A002 (ADVISOR_REPORT_NOT_FOUND, ADVISOR_REPORT_GENERATION_FAILED)
  - External: E502 (EXTERNAL_API_FAILED)
  - System: SYS001–SYS003
  (spec 08 §1, spec 10 error tables)
- [x] Implement `global/exception/DomainException` carrying `ErrorCode` and optional `detailMessage` (spec 16 §5)
- [x] Implement `global/exception/GlobalExceptionHandler` handling 9 exception types: `DomainException`, `MethodArgumentNotValidException`, `HttpMessageNotReadableException`, `MethodArgumentTypeMismatchException`, `AccessDeniedException`, `NoResourceFoundException`, `MaxUploadSizeExceededException`, `AiCallException`, `Exception` (spec 16 §3)

### Global Security
- [x] Implement `global/security/TokenProvider` interface (spec 08 §1)
- [x] Implement `global/security/JwtTokenProvider` with HS256, subject=userId, 1h lifetime (spec 16 §2)
- [x] Implement `global/security/RedisTokenRepository` with access token (1h) and refresh token (7d) key patterns and `deleteAll()` (spec 16 §2)
- [x] Implement `global/security/JwtAuthenticationFilter` with signature check → Redis whitelist → MDC setup → `UserContext`; dev mode reads `X-User-Id` header (spec 16 §2)
- [x] Implement `global/security/SecurityConfig` — STATELESS, permitAll for `auth/**` and `/actuator/health`, IP-restrict `internal/**`, `BCryptPasswordEncoder(10)` (spec 16 §2)
- [x] Implement `global/security/UserContext` ThreadLocal with `setUserId`, `getUserId`, `clear` (spec 16 §2)
- [x] Implement `global/security/CurrentUser` annotation (`@Target(PARAMETER)`) (spec 16 §2)
- [x] Implement `global/security/CurrentUserArgumentResolver` — resolves `@CurrentUser Long userId` from `UserContext`; throws `UNAUTHORIZED` if empty (spec 16 §2)

### Global AOP & Lock
- [x] Implement `global/aop/LoggingAspect` — `@Around` on `*ServiceImpl`, logs arg count only (no PII), elapsed ms, traceId (spec 16 §4)
- [x] Implement `global/lock/DistributedLock` annotation with `key` (SpEL), `leaseTime`, `waitTime` (spec 16 §4)
- [x] Implement `global/lock/LockManager` interface with `acquire` and `release` (spec 16 §4)
- [x] Implement `global/lock/RedisLockManager` with `setIfAbsent` spin-wait and value-guarded release (spec 16 §4)
- [x] Implement `global/lock/DistributedLockAspect` — SpEL key parsing, acquire/release, throws `INTERNAL_SERVER_ERROR` on failure (spec 16 §4)

### Global AI
- [x] Implement `global/ai/AiFailureType` enum: `TIMEOUT, RATE_LIMIT, INVALID_JSON, SCHEMA_VALIDATION_FAILED, LOW_CONFIDENCE, PROVIDER_ERROR` (spec 08 §1)
- [x] Implement `global/ai/AiCallException` carrying `AiFailureType` and `useCase` (spec 08 §1)
- [x] Implement `global/ai/AiProvider` and `global/ai/AiProviderProperties` config beans — model routing table: `gpt-4o-mini` for resume/github/job/match, `gpt-4o` for advisor (spec 04 §21, spec 08 §1)
- [x] Implement `global/ai/AiClient` interface and `global/ai/OpenAiCompatibleAiClient` implementation (spec 08 §1)
- [x] Implement `global/ai/ClaudeAiClient` implementation (spec 08 §1)
- [x] Implement `global/ai/AiJsonParser` with JSON parse and type coercion (number fields arriving as strings) (spec 08 §1)
- [x] Implement `global/ai/AiFallbackPolicy` (spec 08 §1)
- [x] Implement `global/ai/AiStructuredExtractor` interface with methods: `analyzeResume`, `normalizeJob`, `explainMatch`, `extractGithubSkills` (spec 08 §1)
- [x] Implement `global/ai/AiStructuredExtractorImpl` with retry logic and `AiCallHistory` persistence (spec 08 §1)

### Global Storage & Config
- [x] Implement `global/storage/FileStorage` interface and `global/storage/StoredFile` value object (spec 08 §1)
- [x] Implement `global/storage/LocalFileStorage` adapter (spec 08 §1)
- [x] Implement `global/storage/S3FileStorage` adapter (spec 08 §1)
- [x] Implement `global/config/MongoConfig` — UUID representation + remove `_class` field (spec 08 §1)
- [x] Implement `global/config/RedisConfig` — Redis client, `StringRedisTemplate`, `ObjectMapper` (spec 08 §1)
- [x] Implement `global/config/WebConfig` — CORS configuration, register `CurrentUserArgumentResolver` via `addArgumentResolvers()` (spec 16 §2, spec 08 §1)
- [x] Implement `global/config/AsyncConfig` — `@EnableAsync`, configure `ThreadPoolTaskExecutor` for `@TransactionalEventListener` methods to avoid blocking the main transaction thread (spec 08 §1)
- [x] Implement `global/config/JacksonConfig` — `ObjectMapper` bean with `JavaTimeModule`, `WRITE_DATES_AS_TIMESTAMPS=false` for `LocalDateTime` serialization (spec 08 §1)
- [x] Implement `global/config/DataInitializer` — seed `SkillTaxonomy`, `RoleTaxonomy`, `JobSourceConfig` on startup (spec 08 §1)

### Auth Domain
- [x] Implement `domain/auth/dto/AuthDto` with nested records: `SignupRequest`, `SignupResponse`, `LoginRequest`, `LoginResponse`, `TokenResponse` (spec 08 §2)
- [x] Implement `domain/auth/service/AuthService` interface (spec 08 §2)
- [x] Implement `domain/auth/service/AuthServiceImpl` — `signup`, `login`, `reissue`, `logout`; access token via body, refresh token via `HttpOnly` cookie (spec 08 §2)
- [x] Implement `domain/auth/controller/AuthController` with `POST /api/v1/auth/signup`, `POST /api/v1/auth/login`, `POST /api/v1/auth/reissue`, `POST /api/v1/auth/logout` (spec 10 §1)

### User Domain
- [x] Implement `domain/user/entity/User` JPA entity (spec 08 §3)
- [x] Implement `domain/user/entity/UserStatus` enum (`ACTIVE`, `DEACTIVATED`) (spec 08 §3)
- [x] Implement `domain/user/dto/UserDto` with nested records for all user API shapes (spec 08 §3)
- [x] Implement `domain/user/event/UserCreatedEvent`, `UserUpdatedEvent`, `UserDeactivatedEvent` (spec 08 §3)
- [x] Implement `domain/user/repository/UserRepository` port interface with `getByIdOrThrow()` (spec 08 §3)
- [x] Implement `domain/user/repository/JpaUserRepository` Spring Data JPA interface (spec 08 §3)
- [x] Implement `domain/user/repository/UserRepositoryAdapter` translating persistence misses to `DomainException` (spec 08 §3)
- [x] Implement `domain/user/service/UserService` interface (spec 08 §3)
- [x] Implement `domain/user/service/UserServiceImpl` — publish events after state changes (spec 08 §3)
- [x] Implement `domain/user/controller/UserController` with `GET /api/v1/users/me`, `PATCH /api/v1/users/me`, `DELETE /api/v1/users/me` (spec 10 §1-B)

### Taxonomy Domain
- [x] Implement `domain/taxonomy/entity/SkillTaxonomy` and `domain/taxonomy/entity/RoleTaxonomy` MongoDB documents (spec 08 §11)
- [x] Implement `domain/taxonomy/dto/TaxonomyDto` (spec 08 §11)
- [x] Implement `domain/taxonomy/repository/SkillTaxonomyRepository`, `RoleTaxonomyRepository` port interfaces (spec 08 §11)
- [x] Implement `domain/taxonomy/repository/MongoSkillTaxonomyRepository` and `MongoRoleTaxonomyRepository` (spec 08 §11)
- [x] Implement `domain/taxonomy/service/TaxonomyService` interface and `TaxonomyServiceImpl` (spec 08 §11)
- [x] Implement `domain/taxonomy/controller/TaxonomyController` with `GET /api/v1/taxonomy/skills` and `GET /api/v1/taxonomy/roles` (spec 10 §10)

### M0 Tests
- [x] Implement `test/support/SecurityTestSupport` with `withUser(Long userId)` `RequestPostProcessor` for `@WebMvcTest` slices (spec 16 §7)
- [x] Implement `BaseIntegrationTest` base class using Testcontainers singleton containers (spec 06 §1)
- [x] Implement `global/exception/GlobalExceptionHandlerTest` (`@WebMvcTest`) — verify all 9 handler types return correct `ApiResponse` shape with `traceId` (spec 08 §15)
- [x] Implement `global/security/JwtAuthenticationFilterTest` (`@ExtendWith(MockitoExtension)`) — valid token, expired token, missing Redis key, dev mode `X-User-Id` (spec 08 §15)
- [x] Implement `global/lock/DistributedLockAspectTest` (`@SpringBootTest` with Redis) — acquire, release, timeout (spec 08 §15)
- [x] Write integration test: `POST /api/v1/auth/signup` → `POST /api/v1/auth/login` → `GET /api/v1/users/me` end-to-end (spec 06 §1)
- [x] Write integration test: `/actuator/health` returns `UP` (spec 06 §1)
- [x] Write integration test: `DataInitializer` seeds taxonomy, `GET /api/v1/taxonomy/skills` returns non-empty list (spec 06 §1)

---

## M1: Candidate and Resume

### Resume Domain — Entities & Events
- [x] Implement `domain/resume/entity/Resume` MongoDB document with status, fileName, storagePath, userId, active flag (spec 08 §4)
- [x] Implement `domain/resume/entity/ResumeStatus` enum (`UPLOADED`, `ANALYZING`, `ANALYZED`, `FAILED`) with `isAnalyzed()`, `isFailed()` helpers (spec 16 §5)
- [x] Implement `domain/resume/entity/ResumeAnalysisResult` embedded document (spec 08 §4)
- [x] Implement `domain/resume/event/ResumeUploadedEvent`, `ResumeAnalyzedEvent`, `ResumeAnalysisFailedEvent` (spec 08 §4)
- [x] Implement `domain/resume/event/ResumeAnalysisStartedEvent` — published when analysis worker picks up the job (spec 08 §4)
- [x] Implement `domain/resume/event/ResumeActivatedEvent` — published when a resume is set as active via `PATCH /api/v1/resumes/{resumeId}/active` (spec 02 §8, spec 08 §4)
- [x] Implement `domain/resume/event/ResumeEventListener` — queues analysis after transaction commit (spec 08 §4)

### Resume Domain — Repository & Service
- [x] Implement `domain/resume/repository/ResumeRepository` port interface with `getByIdOrThrow()` (spec 08 §4)
- [x] Implement `domain/resume/repository/MongoResumeRepository` Spring Data adapter (spec 08 §4)
- [x] Implement `domain/resume/dto/ResumeDto` with nested records: `UploadResponse`, `ListResponse(items)`, `ListItem`, `DetailResponse`, `AnalysisResponse`, `SetActiveResponse(resumeId,active)` (spec 08 §4)
- [x] Implement `domain/resume/service/ResumeService` interface (spec 08 §4)
- [x] Implement `domain/resume/service/ResumeServiceImpl` — `uploadResume` stores file, saves `Resume`, publishes `ResumeUploadedEvent`; `setActive` validates `ANALYZED` status before switching active flag (spec 08 §4)
- [x] Implement `domain/resume/service/ResumeAnalysisService` interface (spec 08 §4)
- [x] Implement `domain/resume/service/ResumeAnalysisServiceImpl` stub — extract text, call AI extractor (stub), validate, publish `ResumeAnalyzedEvent` or `ResumeAnalysisFailedEvent` (spec 08 §4)
- [x] Implement `domain/resume/worker/ResumeAnalysisWorker` — `@Scheduled(fixedDelay=500)`, pops from `queue:resume-analysis`, sets MDC, calls `ResumeAnalysisService.analyze()` (spec 08 §14)

### Resume Domain — Controller & Endpoints
- [x] Implement `domain/resume/controller/ResumeController` (spec 08 §4)
- [x] Implement `POST /api/v1/resumes` — multipart PDF upload, file-type and size validation (spec 10 §2)
- [x] Implement `GET /api/v1/resumes` — list resumes for current user (spec 10 §2)
- [x] Implement `GET /api/v1/resumes/{resumeId}` — get resume detail (spec 10 §2)
- [x] Implement `GET /api/v1/resumes/{resumeId}/analysis` — get analysis result (spec 10 §2)
- [x] Implement `PATCH /api/v1/resumes/{resumeId}/active` — set active resume, validates `ANALYZED` status (US-003) (spec 10 §2)
- [x] Implement `DELETE /api/v1/resumes/{resumeId}` — reject if active and no other evidence source (spec 10 §2)

### Candidate Domain
- [x] Implement `domain/candidate/entity/SkillEvidence`, `EvidenceSet` value objects (spec 08 §5)
- [x] Implement `domain/candidate/entity/CandidateSkill`, `CandidateProject` embedded documents (spec 08 §5)
- [x] Implement `domain/candidate/entity/RoleFitProfile` embedded document (spec 08 §5)
- [x] Implement `domain/candidate/entity/CandidatePreference` MongoDB document (spec 08 §5)
- [x] Implement `domain/candidate/entity/CandidateGraph` MongoDB document — `version`, `status` (`BUILDING`, `READY`, `EMPTY`), `skills`, `projects`, `roleFits`, `preferences`, `primaryRoleCategory` (spec 08 §5)
- [x] Implement `domain/candidate/event/CandidateGraphUpdatedEvent` and `CandidateEventListener` (spec 08 §5)
- [x] Implement `domain/candidate/repository/CandidateGraphRepository` and `MongoCandidateGraphRepository` (spec 08 §5)
- [x] Implement `domain/candidate/repository/CandidatePreferenceRepository` and `MongoCandidatePreferenceRepository` (spec 08 §5)
- [x] Implement `domain/candidate/dto/CandidateDto` with nested records: `GraphResponse`, `PreferenceRequest`, `PreferenceResponse` (spec 08 §5)
- [x] Implement `domain/candidate/service/SkillProfileBuilder`, `ProjectProfileBuilder`, `RoleFitClassifier` (spec 08 §5)
- [x] Implement `domain/candidate/service/CandidateGraphBuilder` — rebuilds graph from resume analysis result and GitHub evidence (spec 08 §5)
- [x] Implement `domain/candidate/service/CandidateService` interface and `CandidateServiceImpl` — `getGraph`, `updatePreferences` (spec 08 §5)
- [x] Implement `domain/candidate/controller/CandidateController` with `GET /api/v1/candidates/me/graph` and `PATCH /api/v1/candidates/me/preferences` (spec 10 §3)

### M1 Tests
- [x] Implement `domain/resume/controller/ResumeControllerTest` (`@WebMvcTest`) — upload valid PDF returns 200, missing file returns 400, file too large returns C005 (spec 08 §15)
- [x] Implement `domain/resume/service/ResumeServiceTest` (`@ExtendWith(MockitoExtension)`) — upload queues event, set-active rejects non-ANALYZED resume (spec 06 §2)
- [x] Implement `domain/resume/service/ResumeAnalysisServiceTest` (`@ExtendWith(MockitoExtension)`) — analysis failure does not corrupt graph state (spec 06 §2)
- [x] Implement `domain/candidate/service/CandidateGraphBuilderTest` (`@ExtendWith(MockitoExtension)`) — graph rebuild increments version and publishes event (spec 08 §15)
- [x] Implement `domain/candidate/entity/CandidateGraphTest` (plain JUnit 5) — verify graph invariants (spec 08 §15)
- [x] Write test: upload file exceeding 10 MB is rejected with `RESUME_TOO_LARGE` (spec 06 §2)
- [x] Write test: cannot set active an un-analyzed resume returns `INVALID_RESUME_STATUS` (spec 06 §2)
- [x] Write test: `PATCH /api/v1/users/me` with valid name updates user and returns updated name (spec 10 §1-B)
- [x] Write test: `DELETE /api/v1/users/me` soft-deletes account — subsequent `GET /api/v1/users/me` returns `DEACTIVATED` status (spec 10 §1-B)

---

## M2: Resume AI Analysis

### PDF Extraction
- [x] Implement `domain/resume/service/PdfTextExtractor` — Apache PDFBox adapter, extracts plain text from PDF bytes (spec 06 §3)
- [x] Implement `domain/resume/service/OcrTextExtractor` interface and stub implementation for scanned-PDF fallback (spec 06 §3)

### AI Extraction Pipeline
- [x] Implement `domain/resume/service/AiResumeExtractor` — thin delegate to `AiStructuredExtractor.analyzeResume()` (spec 08 §1)
- [x] Define JSON schema for resume extraction AI output and implement schema validation (spec 06 §3) — `ResumeExtractionSchema.SCHEMA` + `ResumeAnalysisValidator.validateRawJson()`
- [x] Implement skill taxonomy mapping in `ResumeAnalysisServiceImpl` — map raw AI skill names to `SkillTaxonomy` IDs (spec 06 §3)
- [x] Implement evidence generation from resume text — create `SkillEvidence` with source `RESUME` and excerpt (spec 06 §3)
- [x] Implement `domain/resume/service/ResumeAnalysisValidator` — validates AI extraction output schema and confidence thresholds (spec 08 §4)
- [x] Wire `ResumeAnalysisServiceImpl` to PDF extractor → AI extractor → schema validator → taxonomy mapper → graph build (spec 08 §4)

### Audit Domain (required by AI calls)
- [x] Implement `domain/audit/entity/AiCallHistory` MongoDB document — `useCase`, `model`, `tokensUsed`, `durationMs`, `failureType`, `createdAt` (spec 08 §12)
- [x] Implement `domain/audit/repository/AiCallHistoryRepository` port and `MongoAiCallHistoryRepository` Spring Data adapter (spec 08 §12 — required by `AiStructuredExtractorImpl` for `AiCallHistory` persistence)
- [x] Implement `domain/audit/entity/ActivityLog` and `JobCollectionHistory` documents (spec 08 §12)
- [x] Implement `domain/audit/repository/ActivityLogRepository` and `MongoActivityLogRepository` (spec 08 §12)
- [x] Implement `domain/audit/service/AuditService` interface and `AuditServiceImpl` — never throw, always catch and log (spec 08 §12)
- [x] Implement `domain/audit/event/AuditEventListener` (spec 08 §12)

### M2 Tests
- [x] Write test: extract text from fixture PDF returns non-empty string (spec 06 §3)
- [x] Write test: parse Korean resume fixture produces expected `SkillProfile` (spec 06 §3)
- [x] Write test: parse English resume fixture produces expected `SkillProfile` (spec 06 §3)
- [x] Write test: malformed AI JSON output triggers `AiCallException(INVALID_JSON)` and does not corrupt existing graph (spec 06 §3)
- [x] Write test: AI output with valid skills generates `SkillEvidence` with source `RESUME` (spec 06 §3)

---

## M3: GitHub Analysis

### GitHub Domain — Entities & Events
- [x] Implement `domain/github/entity/GithubProfile` MongoDB document — `userId`, `username`, `encryptedToken`, `connectedByOAuth`, `connectedAt` (spec 08 §6)
- [x] Implement `domain/github/entity/GithubRepositoryAnalysis` MongoDB document (spec 08 §6)
- [x] Implement `domain/github/entity/GithubSyncStatus` document — `syncId`, `userId`, `status`, `startedAt`, `completedAt`, `analyzedCount`, `skippedCount`, `failedCount`, `excludedCount` (spec 08 §6)
- [x] Implement `domain/github/dto/GithubDto` with nested records: `ConnectRequest(mode,code,username)`, `ConnectResponse(githubProfileId,username,connectedByOAuth)`, `SyncResponse(syncId,status)`, `SyncStatusResponse(syncId,status,analyzedCount,skippedCount,failedCount,excludedCount,startedAt,completedAt)`, `RepositoryItem(repositoryId,name,fullName,included,analysisStatus,skills)` (spec 08 §6)
- [x] Implement `domain/github/event/GithubConnectedEvent`, `GithubSyncedEvent`, `GithubSyncFailedEvent`, `GithubEventListener` (spec 08 §6)
- [x] Implement `domain/github/event/GithubDisconnectedEvent` — published when a user disconnects GitHub via `DELETE /api/v1/github`; payload: githubProfileId, userId (spec 02 §8, spec 08 §6)
- [x] Implement `domain/github/event/GithubSyncStartedEvent` — published when sync worker picks up the job (spec 08 §6)

### GitHub Domain — Repository & Client
- [x] Implement `domain/github/repository/GithubProfileRepository` and `MongoGithubProfileRepository` (spec 08 §6)
- [x] Implement `domain/github/repository/GithubRepositoryAnalysisRepository` and `MongoGithubRepositoryAnalysisRepository` (spec 08 §6)
- [x] Implement `domain/github/repository/GithubSyncStatusRepository` port and `MongoGithubSyncStatusRepository` Spring Data adapter (spec 08 §6 — required for `GET /api/v1/github/sync/{syncId}` and sync lifecycle tracking)
- [x] Implement `domain/github/client/GithubRepositoryFile` and `RepositorySnapshot` value objects (spec 08 §6)
- [x] Implement `domain/github/client/GithubClient` interface with `exchangeCodeForToken`, `fetchUserProfile`, `fetchRepositories`, `fetchRepositoryFiles` (spec 08 §6)
- [x] Implement `domain/github/client/GithubRestClient` — AES-256 token encryption/decryption, calls GitHub REST API (spec 08 §6)

### GitHub Domain — Analyzers & Service
- [x] Implement `RepositoryFileAnalyzer` interface with `analyze(List<GithubRepositoryFile>) : List<SkillEvidence>` (spec 08 §6)
- [x] Implement `domain/github/service/RepositoryFilter` — decides which repositories to include or skip based on include/exclude flag and content hash (spec 08 §6)
- [x] Implement `domain/github/service/analyzer/DependencyAnalyzer` — detect frameworks from `build.gradle`, `pom.xml`, `package.json` (spec 06 §4)
- [x] Implement `domain/github/service/analyzer/DockerAnalyzer` — detect Docker skills from `Dockerfile` (spec 06 §4)
- [x] Implement `domain/github/service/analyzer/WorkflowAnalyzer` — detect CI/CD from `.github/workflows/*.yml` (spec 08 §6)
- [x] Implement `domain/github/service/analyzer/ReadmeAnalyzer` — AI-assisted README skill extraction (spec 08 §6)
- [x] Implement `domain/github/service/AiGithubEvidenceExtractor` — delegate to `AiStructuredExtractor.extractGithubSkills()` (spec 08 §1)
- [x] Implement `domain/github/service/GithubAnalysisService` interface and `GithubAnalysisServiceImpl` — orchestrate file fetch, run all analyzers, skip unchanged repos (content hash check) (spec 08 §6)
- [x] Implement `domain/github/service/GithubService` interface and `GithubServiceImpl` — OAuth connect flow (`connectByOAuth`, `connectByUsername`), public username mode, `disconnect()`, `getSyncStatus(syncId, userId)`, sync dispatch with `@DistributedLock` (spec 08 §6)
- [x] Implement `domain/github/worker/GithubSyncWorker` — polls `queue:github-sync`, updates `GithubSyncStatus` (IN_PROGRESS → COMPLETED), calls `GithubAnalysisService` per repo, increments analyzedCount/skippedCount/failedCount, triggers `candidateGraphBuilder.rebuild()` (spec 08 §13, spec 13 §4b)

### GitHub Domain — Controller & Endpoints
- [x] Implement `domain/github/controller/GithubController` (spec 08 §6)
- [x] Implement `POST /api/v1/github/connect` — OAuth mode and public-username mode (spec 10 §4)
- [x] Implement `POST /api/v1/github/sync` — returns `syncId` immediately, queues async sync (spec 10 §4)
- [x] Implement `GET /api/v1/github/repositories` — list analysed repositories (spec 10 §4)
- [x] Implement `PATCH /api/v1/github/repositories/{repositoryId}` — toggle include/exclude (spec 10 §4)
- [x] Implement `GET /api/v1/github/sync/{syncId}` — poll sync status with counts (US-011) (spec 10 §4)
- [x] Implement `DELETE /api/v1/github` — remove token, retain evidence (US-010) (spec 10 §4)

### M3 Tests
- [x] Implement `domain/github/service/GithubAnalysisServiceTest` (`@ExtendWith(MockitoExtension)`) — sync mocked repositories populates evidence (spec 08 §15)
- [x] Implement `domain/github/client/GithubRestClientTest` (`@SpringBootTest` + WireMock) — exchange code, fetch profile, fetch files (spec 08 §15)
- [x] Write test: connect public username creates `GithubProfile` with `connectedByOAuth=false` (spec 06 §4)
- [x] Write test: disconnect removes `encryptedToken` but retains `GithubRepositoryAnalysis` evidence (spec 06 §4)
- [x] Write test: poll sync status returns `analyzedCount`, `skippedCount`, `failedCount`, `excludedCount` (spec 06 §4)
- [x] Write test: skip unchanged repository when content hash matches (spec 06 §4)
- [x] Write test: `DependencyAnalyzer` detects Spring Boot from `build.gradle` (spec 06 §4)
- [x] Write test: `DockerAnalyzer` detects Docker skill from `Dockerfile` (spec 06 §4)

---

## M4: Job Model and Search

### Job Domain — Entities & Events
- [x] Implement `domain/job/entity/JobStatus` enum (`ACTIVE`, `EXPIRED`, `NEEDS_REVIEW`) (spec 08 §7)
- [x] Implement `domain/job/entity/EmploymentType` enum with `@JsonCreator fromValue` and `UNKNOWN` default (spec 16 §5)
- [x] Implement `domain/job/entity/RemoteType`, `ExperienceLevel`, `RoleCategory` enums with `UNKNOWN` defaults (spec 08 §7)
- [x] Implement `domain/job/entity/RawJob` MongoDB document — source, rawContent, contentHash, collectedAt (spec 08 §7)
- [x] Implement `domain/job/entity/Job` MongoDB document — normalized fields, `requiredSkills`, `preferredSkills`, `applyUrl`, `jobStatus`, `roleCategory` (spec 08 §7)
- [x] Implement `domain/job/event/RawJobCollectedEvent`, `JobNormalizedEvent`, `JobExpiredEvent`, `JobEventListener` (spec 08 §7)
- [x] Implement `domain/job/event/JobCollectionStartedEvent` — published when a collection run begins (spec 08 §7)
- [x] Implement `domain/job/event/JobCollectionFailedEvent` — published when a collection run fails entirely (spec 08 §7)
- [x] Implement `domain/job/event/JobSavedEvent` — published when a user saves a job (spec 08 §7)
- [x] Implement `domain/job/event/JobUnsavedEvent` — published when a user unsaves a job (spec 08 §7)
- [x] Implement `domain/job/dto/JobDto` with nested records: `SearchItem`, `DetailResponse`, `ApplyClickResponse(jobId,applyUrl)`, `SaveResponse(jobId,savedAt)`, `SavedItem(jobId,title,companyName,savedAt)` (spec 08 §7)

### Job Domain — Repository & Service
- [x] Implement `domain/job/repository/RawJobRepository` port and `MongoRawJobRepository` (spec 08 §7)
- [x] Implement `domain/job/repository/JobRepository` port with `getByIdOrThrow()` (spec 08 §7)
- [x] Implement `domain/job/repository/MongoJobRepository` Spring Data base interface (spec 08 §7)
- [ ] Implement `domain/job/repository/MongoJobRepositoryCustom` interface with `searchByFilters`, `findByVectorEmbeddingNearest`, `findByAtlasSearch` (spec 08 §7)
- [ ] Implement `domain/job/repository/MongoJobRepositoryCustomImpl` — cursor-paginated keyword/filter search with stable ordering (spec 08 §7)
- [x] Implement `domain/job/service/JobService` interface (all 7 methods) and `JobServiceImpl` — M4 implements `searchJobs`, `getJob`; remaining methods added in M9 (spec 08 §7)
- [x] Implement `domain/job/controller/JobController` (spec 08 §7)
- [x] Implement `GET /api/v1/jobs` — query params: `keyword`, `country`, `roleCategory`, `employmentType`, `remoteType`, `experienceLevel`, `source`, `skill`, `size`, `cursor`, `sort`; cursor-paginated (spec 10 §5)
- [x] Implement `GET /api/v1/jobs/{jobId}` — detail with embedded match score and skill breakdown (spec 10 §5)

### M4 Tests
- [x] Implement `domain/job/controller/JobControllerTest` (`@WebMvcTest`) — search returns 200, invalid enum param returns 400 (spec 08 §15)
- [x] Implement `domain/job/repository/MongoJobRepositoryTest` (`@DataMongoTest` + Testcontainers) — search by keyword, filter by country, filter by employment type, stable cursor pagination (spec 08 §15)
- [x] Write test: search by keyword returns jobs with matching title or description (spec 06 §4)
- [x] Write test: cursor pagination returns stable ordering across pages (spec 06 §4)

---

## M5: Job Collectors

### Collector Domain — Entities & Infrastructure
- [x] Implement `domain/collector/entity/JobSource` enum (`GREENHOUSE`, `LEVER`, `ASHBY`, `SARAMIN`) (spec 08 §8)
- [x] Implement `domain/collector/entity/CollectionRun` MongoDB document — `source`, `status`, `collectedCount`, `failedCount`, `startedAt`, `completedAt` (spec 08 §8)
- [x] Implement `domain/collector/dto/CollectorDto` with `RunRequest` and `RunResponse` records (spec 08 §8)
- [x] Implement `domain/collector/repository/CollectionRunRepository` and `MongoCollectionRunRepository` (spec 08 §8)
- [x] Implement `domain/collector/scheduler/JobCollectionScheduler` — `@Scheduled` cron for each source (spec 08 §8)

### Collector Domain — Service & Implementations
- [x] Implement `domain/collector/service/JobCollector` interface with `source()`, `supports()`, `collect()` (spec 08 §8)
- [x] Implement `domain/collector/service/JobCollectionService` interface and `JobCollectionServiceImpl` — `@DistributedLock`, upsert raw job by content hash, continue after single payload failure (spec 08 §8)
- [x] Implement `domain/collector/service/GreenhouseCollector` — fetch from Greenhouse Jobs API, map to `RawJob` (spec 06 §6)
- [x] Implement `domain/collector/service/LeverCollector` — fetch from Lever Postings API, map to `RawJob` (spec 06 §6)
- [x] Implement `domain/collector/service/AshbyCollector` — conditional on `ASHBY_API_KEY`, graceful skip when absent (spec 06 §6)
- [x] Implement `domain/collector/service/SaraminCollector` — conditional on `SARAMIN_ACCESS_KEY`, graceful skip when absent (spec 06 §6)

### Internal Collector Endpoint
- [x] Implement `POST /internal/api/v1/collectors/jobs/run` — IP-restricted, triggers collection for a given source (spec 10 §11)

### M5 Tests
- [x] Implement `domain/collector/service/JobCollectionServiceTest` (`@ExtendWith(MockitoExtension)`) — upsert duplicate raw job, mark partial success (spec 08 §15)
- [x] Implement `domain/collector/service/GreenhouseCollectorTest` (`@SpringBootTest` + WireMock) — fetch mocked API, produce correct `RawJob` (spec 08 §15)
- [x] Implement `domain/collector/service/LeverCollectorTest` (`@SpringBootTest` + WireMock) — fetch mocked API, produce correct `RawJob` (spec 08 §15)
- [x] Write test: collection continues after one payload parse failure (spec 06 §6)
- [x] Write test: `AshbyCollector` is skipped gracefully when `ASHBY_API_KEY` is absent (spec 06 §6)
- [x] Write test: `SaraminCollector` is skipped gracefully when `SARAMIN_ACCESS_KEY` is absent (spec 06 §6)

---

## M6: Job Normalization

### Normalization Domain
- [ ] Implement `domain/job/service/AiJobNormalizer` — thin delegate to `AiStructuredExtractor.normalizeJob()` (spec 08 §1) — `JobNormalizationServiceImpl`에 통합됨
- [ ] Implement `domain/job/service/JobNormalizationValidator` — validates AI output fields, marks `NEEDS_REVIEW` on low confidence (spec 08 §7) — `JobNormalizationServiceImpl`에 통합됨
- [ ] Implement `domain/job/service/JobNormalizer` domain service — apply URL extraction, role taxonomy mapping, skill taxonomy mapping, set `JobStatus` (spec 08 §7) — `JobNormalizationServiceImpl`에 통합됨
- [x] Implement `domain/job/worker/JobNormalizationWorker` — polls `queue:job-normalization`, calls `JobNormalizer` (spec 08 §14)

### M6 Tests
- [x] Implement `domain/job/service/JobNormalizationServiceTest` (plain JUnit 5) — normalize backend job, normalize internship job, mark low-confidence as `NEEDS_REVIEW`, preserve source URL (spec 08 §15)
- [x] Write test: normalize backend job maps required skills to taxonomy IDs (spec 06 §7)
- [x] Write test: normalize internship job sets `employmentType = INTERNSHIP` (spec 06 §7)
- [x] Write test: AI output with confidence below threshold sets `JobStatus = NEEDS_REVIEW` (spec 06 §7)
- [x] Write test: `applyUrl` is extracted from raw payload and preserved in normalized `Job` (spec 06 §7)

---

## M7: Matching Engine

### Matching Domain — Entities & Events
- [x] Implement `domain/matching/entity/MatchStatus` enum (`STALE`, `CALCULATED`, `STRONG_MATCH`, `FAILED`) (spec 08 §9, spec 02)
- [ ] Implement `domain/matching/entity/SkillScore`, `EvidenceScore`, `RoleScore`, `PreferenceScore`, `FreshnessScore` value objects (spec 08 §9) — `ScoreBreakdown` 필드로 통합됨
- [x] Implement `domain/matching/entity/ScoreBreakdown` aggregating the five sub-scores (spec 08 §9)
- [ ] Implement `domain/matching/entity/MatchScore` with composite score and breakdown (spec 08 §9) — `Match` 엔티티에 통합됨
- [ ] Implement `domain/matching/entity/SkillGap` value object (matched skills, missing skills) (spec 08 §9) — `MatchExplanation`으로 대체
- [x] Implement `domain/matching/entity/Match` MongoDB document — `candidateGraphId`, `candidateGraphVersion`, `jobId`, `jobContentHash`, `score`, `scoreBreakdown`, `matchedSkills`, `missingSkills`, `explanation`, `status`, `calculatorVersion`, `calculatedAt` (spec 08 §9, spec 11 §matches)
- [x] Implement `domain/matching/dto/MatchDto` with nested records: `ListItem`, `DetailResponse`, `ScoreBreakdownDto` (spec 08 §9)
- [x] Implement `domain/matching/event/MatchCalculatedEvent`, `StrongMatchFoundEvent`, `MatchEventListener` (spec 08 §9)
- [ ] Implement `domain/matching/event/MatchCalculationStartedEvent` — published when match recalculation worker picks up a job (spec 08 §9) — `MatchRecalculationRequestedEvent`로 대체

### Matching Domain — Repository & Cache
- [x] Implement `domain/matching/repository/MatchRepository` port with `getByIdOrThrow()` (spec 08 §9)
- [x] Implement `domain/matching/repository/MongoMatchRepository` (spec 08 §9)
- [x] Implement `domain/matching/repository/RedisMatchCacheRepository` — TTL-keyed per user, invalidation on graph version change (spec 08 §9)

### Matching Domain — Scorers & Service
- [ ] Implement `domain/matching/service/SkillMatchScorer` — exact + partial skill match with penalty for missing required skills (spec 08 §9) — `MatchCalculator`에 통합됨
- [ ] Implement `domain/matching/service/EvidenceMatchScorer` — bonus for strong GitHub evidence (spec 08 §9) — `MatchCalculator`에 통합됨
- [ ] Implement `domain/matching/service/RoleFitScorer` — role category alignment score (spec 08 §9) — `MatchCalculator`에 통합됨
- [ ] Implement `domain/matching/service/PreferenceMatchScorer` — country, employment type, remote type alignment (spec 08 §9) — `MatchCalculator`에 통합됨
- [ ] Implement `domain/matching/service/FreshnessScorer` — decay factor based on job posted date (spec 08 §9) — `MatchCalculator`에 통합됨
- [x] Implement `domain/matching/service/MatchExplanationBuilder` — optional AI enhancement via `explainMatch()` (spec 08 §1)
- [x] Implement `domain/matching/service/MatchCalculator` — orchestrate all scorers (weights: skill 45%, evidence 25%, role 15%, preference 10%, freshness 5%), save Match, publish `StrongMatchFoundEvent` when score > 70 (spec 08 §8, spec 04 §14, spec 13 §7)
- [x] Implement `domain/matching/service/MatchService` interface and `MatchServiceImpl` (spec 08 §9)
- [x] Implement `domain/matching/worker/MatchRecalculationWorker` — polls `queue:match-recalculation`, marks existing matches `STALE` on graph version change (spec 08 §14)
- [x] Implement `domain/matching/controller/MatchController` with `GET /api/v1/matches` and `GET /api/v1/matches/jobs/{jobId}` (spec 10 §6)

### M7 Tests
- [x] Implement `domain/matching/service/MatchCalculatorTest` (plain JUnit 5) — exact skill match yields high score, strong GitHub evidence improves score, preference mismatch lowers score (spec 08 §15)
- [ ] Implement `domain/matching/service/SkillMatchScorerTest` (plain JUnit 5) — missing required skill applies penalty (spec 08 §15) — `MatchCalculatorTest`로 커버됨
- [ ] Implement `domain/matching/service/EvidenceMatchScorerTest` (plain JUnit 5) — strong evidence increases score over weak evidence (spec 08 §15) — `MatchCalculatorTest`로 커버됨
- [ ] Implement `domain/matching/service/RoleFitScorerTest` (plain JUnit 5) — matching role category yields higher score than mismatched category (spec 08 §9) — `MatchCalculatorTest`로 커버됨
- [ ] Implement `domain/matching/service/PreferenceMatchScorerTest` (plain JUnit 5) — country/employment type/remote type mismatch lowers score; full match yields max score (spec 08 §9) — `MatchCalculatorTest`로 커버됨
- [ ] Implement `domain/matching/service/FreshnessScorerTest` (plain JUnit 5) — old job posting date applies decay; fresh job yields higher score (spec 08 §9) — `MatchCalculatorTest`로 커버됨
- [x] Write test: stale match is marked when candidate graph version changes (spec 06 §8)
- [x] Write test: score > 70 publishes `StrongMatchFoundEvent`; score ≤ 70 does not (spec 02 §15, spec 13 §7)

---

## M8: Advisor Dashboard

### Advisor Domain — Entities & Events
- [x] Implement `domain/advisor/entity/SkillGapResult`, `MarketStats`, `MarketInsight` value objects (spec 08 §10)
- [x] Implement `domain/advisor/entity/AdvisorRecommendation` and `NextAction` value objects (spec 08 §10) — `RecommendedJob`, `NextAction`, `SkillGap`으로 구현됨
- [x] Implement `domain/advisor/entity/AdvisorReportStatus` enum (`QUEUED`, `IN_PROGRESS`, `COMPLETED`, `FAILED`) (spec 08 §10) — `ReportStatus`로 구현됨
- [x] Implement `domain/advisor/entity/AdvisorReport` MongoDB document — `userId`, `status`, `candidateGraphVersion`, `summary`, `skillGaps`, `nextActions`, `marketInsights`, `topRecommendations`, `generatedAt`, `failureReason` (spec 08 §10)
- [x] Implement `domain/advisor/dto/AdvisorDto` with nested records: `DashboardResponse`, `ReportResponse(reportId,status)`, `ReportSummary(reportId,status,generatedAt,candidateGraphVersion,reportType,stale)`, `ReportDetailResponse(reportId,status,summary,skillGaps,nextActions,newJobsFound,strongMatches,applyNow)` (spec 08 §10)
- [x] Implement `domain/advisor/event/AdvisorReportGeneratedEvent` and `AdvisorEventListener` (spec 08 §10)
- [x] Implement `domain/advisor/event/AdvisorReportRequestedEvent` — published when async report generation is triggered (spec 08 §10)

### Advisor Domain — Repository & Cache
- [x] Implement `domain/advisor/repository/AdvisorReportRepository` port with `getByIdOrThrow()` (spec 08 §10)
- [x] Implement `domain/advisor/repository/MongoAdvisorReportRepository` (spec 08 §10)
- [x] Implement `domain/advisor/repository/RedisAdvisorCacheRepository` — key `advisor:user:{userId}:dashboard`, TTL 1h, `get`/`put`/`invalidate`; invalidated on `CandidateGraphUpdatedEvent` and `MatchCalculatedEvent` (spec 08 §10)

### Advisor Domain — Service
- [x] Implement `domain/advisor/service/MarketStatsService` and `MarketTrendAnalyzer` — aggregate job market data from `Job` collection (spec 08 §10)
- [x] Implement `domain/advisor/service/SkillGapAnalyzer` — compare candidate skills against top matching jobs, return `SkillGapResult` list (spec 08 §10)
- [x] Implement `domain/advisor/service/AdvisorReportGenerator` — delegate to `AiStructuredExtractor.generateAdvisorReport()` (spec 08 §1)
- [x] Implement `domain/advisor/service/AdvisorReportValidator` — validates AI-generated advisor report output schema and completeness (spec 08 §10)
- [x] Implement `domain/advisor/service/RuleBasedAdvisorFallback` — deterministic fallback when AI fails (spec 08 §1)
- [x] Implement `domain/advisor/service/AdvisorService` interface and `AdvisorServiceImpl` — `getDashboard` (cache-first), `listReports(userId, cursor)`, async trigger, `getReportDetail` (spec 08 §10)
- [x] Implement `domain/advisor/worker/AdvisorReportWorker` — polls `queue:advisor-report`, calls `AdvisorService` (spec 08 §14)
- [x] Implement `domain/advisor/controller/AdvisorController` (spec 08 §10)
- [x] Implement `GET /api/v1/advisor/dashboard` — returns cached dashboard or rebuilds; incomplete graph returns guidance message (spec 10 §7)
- [x] Implement `GET /api/v1/advisor/reports` — cursor-paginated report list (spec 10 §7)
- [x] Implement `POST /api/v1/advisor/reports` — trigger async report generation, return `QUEUED` status (spec 10 §7)
- [x] Implement `GET /api/v1/advisor/reports/{reportId}` — return completed report or `IN_PROGRESS` status (spec 10 §7)

### M8 Tests
- [x] Implement `domain/advisor/service/AdvisorServiceTest` (`@ExtendWith(MockitoExtension)`) — incomplete graph returns guidance, completed graph returns summary, cached dashboard is served from Redis (spec 08 §15)
- [x] Implement `domain/advisor/service/SkillGapAnalyzerTest` (plain JUnit 5) — missing skill appears in gap list, present skill absent from gap list (spec 08 §15)
- [x] Write test: cached dashboard is returned on second call without rebuilding (spec 06 §9)
- [x] Write test: AI failure falls back to `RuleBasedAdvisorFallback` output (spec 06 §9)

---

## M9: Apply Link and Tracking

### Apply & Saved Job Entities
- [x] Implement `domain/job/entity/ApplyClick` MongoDB document — `userId`, `jobId`, `applyUrl`, `clickedAt` (spec 08 §7)
- [x] Implement `domain/job/entity/SavedJob` MongoDB document — `userId`, `jobId`, `savedAt` (spec 08 §7)
- [x] Implement `domain/job/event/ApplyClickedEvent` (spec 08 §7)
- [x] Implement `domain/job/repository/ApplyClickRepository` and `MongoApplyClickRepository` (spec 08 §7)
- [x] Implement `domain/job/repository/SavedJobRepository` and `MongoSavedJobRepository` (spec 08 §7)

### Apply & Saved Job Endpoints
- [x] Implement `POST /api/v1/jobs/{jobId}/apply-click` — record click, publish `ApplyClickedEvent`, return `applyUrl` (spec 10 §5)
- [x] Implement `POST /api/v1/jobs/{jobId}/save` — save job, idempotent (spec 10 §8)
- [x] Implement `DELETE /api/v1/jobs/{jobId}/save` — unsave job (spec 10 §8)
- [x] Implement `GET /api/v1/jobs/saved` — cursor-paginated saved job list (spec 10 §8)

### Notification Domain
- [x] Implement `domain/notification/entity/NotificationType` enum: `STRONG_MATCH_FOUND`, `RESUME_ANALYSIS_FAILED`, `GITHUB_SYNC_FAILED`, `WEEKLY_REPORT_READY`, `NEW_APPLY_NOW_RECOMMENDATION` (spec 08 §13)
- [x] Implement `domain/notification/entity/Notification` MongoDB document — `userId`, `type`, `message`, `read`, `createdAt` (spec 08 §13)
- [x] Implement `domain/notification/dto/NotificationDto` with `NotificationItem(notificationId,type,message,metadata,read,createdAt)` and `ListResponse(items,nextCursor,hasNext)` records (spec 08 §13)
- [x] Implement `domain/notification/repository/NotificationRepository` and `MongoNotificationRepository` (spec 08 §13)
- [x] Implement `domain/notification/service/NotificationService` interface and `NotificationServiceImpl` (spec 08 §13)
- [x] Implement `domain/notification/event/NotificationCreatedEvent` — published after a `Notification` document is persisted (spec 08 §13)
- [x] Implement `domain/notification/event/NotificationEventListener` — handles `StrongMatchFoundEvent`, `ResumeAnalysisFailedEvent`, `GithubSyncFailedEvent`, `AdvisorReportGeneratedEvent` (spec 08 §13)
- [x] Implement `GET /api/v1/notifications` — cursor-paginated in-app notification list (spec 10 §9)
- [x] Implement `PATCH /api/v1/notifications/{notificationId}/read` — mark as read (spec 10 §9)

### M9 Tests
- [x] Write test: apply click is recorded in `ApplyClick` and `ApplyClickedEvent` is published (spec 06 §10)
- [x] Write test: job with null `applyUrl` results in `hasApplyLink=false` in detail response (spec 06 §10)
- [x] Write test: saved job appears in `GET /api/v1/jobs/saved` response (spec 06 §10)
- [x] Write test: `StrongMatchFoundEvent` creates `Notification` with type `STRONG_MATCH_FOUND` (spec 08 §13)
- [x] Write test: accessing another user's notification via `PATCH /api/v1/notifications/{notificationId}/read` returns `FORBIDDEN (E003)` (spec 10 §9, spec 16 §7)
- [x] Write test: `DELETE /api/v1/jobs/{jobId}/save` on a job not in saved list is idempotent and returns 200 (spec 10 §8)

---

## M10: Production Hardening

### Rate Limiting & Retry
- [x] Add retry policy to `AiStructuredExtractorImpl` — retry on `TIMEOUT` and `RATE_LIMIT` up to configured max, throw `AiCallException` after max retries (spec 06 §11)
- [x] Add retry policy to collector workers — retry transient HTTP failures with exponential backoff (spec 06 §11)
- [x] Add dead-letter behavior for failed queue messages — upgrade `RedisQueueConsumer` from `RPOP` to `RPOPLPUSH` with dead letter queue (spec 08 §14)

### Observability & Monitoring
- [ ] Configure Actuator endpoints: `/actuator/health`, `/actuator/metrics` (IP-restricted), `/actuator/info` (spec 06 §11)
- [x] Add structured JSON logging via Logback with MDC fields: `traceId`, `userId`, `method`, `path` (spec 06 §11)
- [x] Add Micrometer metrics to `JobCollectionServiceImpl`, `JobNormalizationServiceImpl`, and `MatchServiceImpl` (spec 06 §11)

### Admin & Cleanup
- [x] Implement admin view for collection run history (reads `CollectionRun` collection) (spec 06 §11) — `GET /internal/api/v1/collectors/runs`
- [x] Implement scheduled data cleanup job — expire `Job` records with consecutiveMissingRuns >= 3 (spec 06 §11) — `JobExpiryScheduler`로 구현; RawJob retention cleanup은 미구현
- [x] Implement scheduled data cleanup job — remove `Match` records where job has `JobStatus.EXPIRED` (spec 06 §11) — `MatchCleanupScheduler` runs daily at 03:30

### Security Review
- [ ] Security review: verify no PII (resume text, tokens, passwords) appears in any log output (spec 06 §11)
- [ ] Security review: verify AES-256 encryption is applied to all stored GitHub OAuth tokens (spec 08 §6)
- [ ] Security review: verify `HttpOnly; Secure; SameSite=Strict` cookie attributes on refresh token (spec 16 §2)

### M10 Tests
- [x] Write test: `AiStructuredExtractorImpl` retries on `INVALID_JSON`/`PROVIDER_ERROR`, falls back to UNKNOWN after max retries (spec 06 §11) — `AiStructuredExtractorRetryTest` (4 tests)
- [x] Write test: `JobExpiryScheduler` expires jobs with consecutiveMissingRuns >= 3, leaves healthy jobs active (spec 06 §11) — `JobExpirySchedulerTest` (4 tests)
- [x] Write test: transient collector HTTP 503 triggers retry and succeeds (spec 06 §11)
- [ ] Write test: log scrub — no field named `password`, `token`, `encryptedToken`, or `resumeText` appears in log output during a full resume analysis flow (spec 06 §11)

---

---

## Harness Engine & Agent Pipeline

> 기존 M0–M10 구현 완료 후 추가된 AI 오케스트레이션 레이어.

### global/ai/harness/ — 핵심 타입
- [x] `AgentIntent` enum: `DAILY_DIGEST`, `RESUME_MATCHING`, `ONBOARDING`
- [x] `AgentContext` immutable record — `with(key,value)` 체이닝
- [x] `AgentStep`, `AgentPlan`, `AgentMemory`, `InMemoryAgentMemory`
- [x] `AgentTool<I,O>`, `AgentToolRegistry`
- [x] `AgentEvaluator`, `DefaultAgentEvaluator` — `AiJsonParser` 위임
- [x] `AgentRetryManager`, `FallbackPolicyAgentRetryManager` — `AiFallbackPolicy` 위임
- [x] `HarnessLogger` — `AuditService` + MDC runId 래핑
- [x] `AgentWorkflowEngine`, `SequentialAgentWorkflowEngine`
- [x] `AgentContextBuilder`, `DefaultAgentContextBuilder`
- [x] `AgentPlanner`, `DefaultAgentPlanner` — DAILY_DIGEST / RESUME_MATCHING / ONBOARDING (`@Primary`)
- [x] `HarnessProperties` — `@ConfigurationProperties("app.harness")`
- [x] `HarnessEngine`, `HarnessEngineImpl`

### global/ai/harness/token/
- [x] `TokenBudgetManager` — step별 max chars 예산 (`app.harness.budget.*`)
- [x] `TextTruncationStrategy`, `SmartTruncationStrategy` — 앞 70% + 뒤 30%, `[...중략...]`

### global/ai/harness/context/
- [x] `ContextPruner` — 스텝 완료 후 원본 데이터 제거

### global/outbound/ — 멀티채널 알림
- [x] `NotificationChannel` interface
- [x] `DiscordWebhookChannel` — POST /careeros/jobs/daily, X-Webhook-Secret 헤더
- [x] `TelegramNotificationChannel` — `@ConditionalOnProperty("app.telegram.enabled")`
- [x] `NotificationChannelRouter` — 채널별 실패 격리

### domain/github/strategy/
- [x] `PinnedRepoStrategy` — GitHub GraphQL `user.pinnedItems(first:6)`
- [x] `HeuristicRepoStrategy` — README/size/language 점수, max 9개
- [x] `HybridRepoSelectionStrategy` — UserDesignated → Pinned → Heuristic, 최대 15개

### domain/digest/ — DailyDigestAgent
- [x] `JobDigestRecord` entity + repository (`{jobId, digestDate}` 복합 인덱스)
- [x] 5개 스텝: FetchNewJobsStep → ScoreJobsForAllUsersStep → DeduplicateDigestStep → FormatDigestStep → PostToWebhookStep
- [x] `DailyDigestAgent` (interface + impl)
- [x] `DailyDigestScheduler` — `@ConditionalOnProperty`, cron `0 0 8 * * *`

### domain/agent/ — ResumeMatchingAgent
- [x] 4개 스텝: LoadCandidateContextStep → FindSimilarJobsStep → BatchScoreJobsStep → GenerateMatchNarrativeStep
- [x] `ResumeMatchingAgent` (interface + impl), `ResumeMatchingResult` dto

### domain/onboarding/ — OnboardingAgent
- [x] `OnboardingSession` entity + repository (TTL 7일)
- [x] 4개 스텝: ValidateCareerGoalStep → ProcessResumeUploadStep → AnalyzePinnedReposStep → BuildInitialGraphStep

### AgentTool 구현체
- [x] `MatchCalculatorTool` (`match.calculate`)
- [x] `FindSimilarJobsTool` (`job.findSimilar`)
- [x] `FindJobsSince24hTool` (`job.findSince24h`)
- [x] `GenerateNarrativeTool` (`ai.explainMatch`)

### Tests
- [x] `HybridRepoSelectionStrategyTest` — designated first, max 15, dedup, heuristic fill
- [x] `HeuristicRepoStrategyTest` — fork/size exclusion, README ranking, max 9 limit
- [x] `PinnedRepoStrategyTest` — matching repos, empty pins, pinnedMax, case-insensitive
- [x] `BatchScoreJobsStepTest` — top10 descending, scoredJobs in context, no preference

### Wiki
- [x] `wiki/backend/harness.md`

---

## Phase 2: Vector Search (Post-MVP)

> These items are deferred until MongoDB Atlas Vector Search is provisioned and M10 is complete.

- [ ] Configure MongoDB Atlas Vector Search index on `candidate_graphs` and `jobs` collections (spec 04 §21)
- [ ] Implement `global/ai/EmbeddingService` — calls `text-embedding-3-small`, 1536 dims, excludes PII (spec 04 §21)
- [ ] Add `embedding` field to `CandidateGraph` entity (candidate: role summary + skills + projects + preferences)
- [ ] Add `embedding` field to `Job` entity (job: title + role category + required skills + description summary)
- [ ] Wire `CandidateGraphBuilder.rebuild()` to call `EmbeddingService.embedCandidate()` after all scorers (spec 13 §3)
- [ ] Implement `findByVectorEmbeddingNearest` in `MongoJobRepositoryCustomImpl` (spec 08 §6)
- [ ] Add semantic job search option to `GET /api/v1/jobs` via Atlas Vector Search
- [ ] Add vision LLM resume layout review endpoint (spec 04 §4 — Phase 2 only)

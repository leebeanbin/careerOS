# CareerOS Backend Architecture Specification v1.0

## 1. Overview

The backend should be implemented as a Spring Boot application with simple DDD package boundaries.

The first implementation can be a modular monolith. Separate services can be extracted later when collection, matching, or AI workloads become heavy.

## 2. Recommended Stack

- Java 17
- Spring Boot 3.3.x
- Spring Web
- Spring Security
- Spring Data MongoDB
- Spring Data JPA
- MongoDB Atlas
- PostgreSQL
- Redis
- Gradle
- JUnit 5
- Testcontainers
- RestAssured or MockMvc
- GitHub API client
- OpenAI or Claude API client

## 3. Package Structure

CareerOS follows the `openFinance` structure:

```text
com.careeros
├── CareerOsApplication.java
├── domain
│   ├── user
│   │   ├── controller
│   │   ├── service
│   │   ├── repository
│   │   ├── entity
│   │   ├── dto
│   │   └── event
│   ├── candidate
│   ├── resume
│   ├── github
│   ├── job
│   ├── collector
│   ├── matching
│   ├── advisor
│   ├── taxonomy
│   ├── notification
│   └── audit
└── global
    ├── common
    ├── config
    ├── exception
    ├── security
    ├── lock
    ├── aop
    ├── storage
    ├── ai
    └── event
```

Each domain follows this file layout:

```text
domain/{domain}/
  controller/   XxxController.java
  service/      XxxService.java
                XxxServiceImpl.java
  repository/   XxxRepository.java
                XxxRepositoryAdapter.java
                JpaXxxRepository.java
                MongoXxxRepository.java
  entity/       Xxx.java
  dto/          XxxDto.java
  event/        XxxCreatedEvent.java
                XxxEventListener.java
```

This intentionally mirrors `openFinance`: Controller depends on Service interface, ServiceImpl depends on Repository port, RepositoryAdapter owns persistence-specific error handling.

## 4. Layer Responsibilities

### Controller

- HTTP request and response mapping.
- Authentication principal extraction.
- No business logic.

### Service

- Use case orchestration.
- Transaction boundary.
- Domain method invocation.
- Event publishing.
- All controllers depend on service interfaces only.

### Domain

- Entities.
- Value objects.
- Domain services.
- Domain events.
- Business rules.

### Repository

- Repository port interfaces live in each domain.
- JPA domains use `RepositoryAdapter + JpaXxxRepository`.
- MongoDB domains can use `MongoXxxRepository` directly implementing the port when simple.
- External API clients and file storage adapters live under `global` or the owning domain when source-specific.

## 5. REST API Design

> **NOTE:** This section lists endpoint groups for reference. The authoritative, implementation-ready API contracts (with exact URL paths, request/response schemas, and error cases) are in `docs/specs/10_API_Contract_Specification.md`. The URLs below use the canonical `/api/v1/` prefix — earlier drafts without this prefix are deprecated.

### Auth

```http
POST /api/v1/auth/signup
POST /api/v1/auth/login
POST /api/v1/auth/reissue
POST /api/v1/auth/logout
```

### User

```http
GET /api/v1/users/me
PATCH /api/v1/users/me
DELETE /api/v1/users/me
```

### Resume

```http
POST /api/v1/resumes
GET /api/v1/resumes
GET /api/v1/resumes/{resumeId}
GET /api/v1/resumes/{resumeId}/analysis
PATCH /api/v1/resumes/{resumeId}/active
DELETE /api/v1/resumes/{resumeId}
```

### Candidate

```http
GET /api/v1/candidates/me/graph
PATCH /api/v1/candidates/me/preferences
```

### GitHub

```http
POST /api/v1/github/connect
POST /api/v1/github/sync
GET /api/v1/github/sync/{syncId}
GET /api/v1/github/repositories
PATCH /api/v1/github/repositories/{repositoryId}
DELETE /api/v1/github
```

### Jobs

```http
GET /api/v1/jobs
GET /api/v1/jobs/{jobId}
POST /api/v1/jobs/{jobId}/save
DELETE /api/v1/jobs/{jobId}/save
GET /api/v1/jobs/saved
POST /api/v1/jobs/{jobId}/apply-click
```

### Matching

```http
GET /api/v1/matches
GET /api/v1/matches/jobs/{jobId}
```

### Advisor

```http
GET /api/v1/advisor/dashboard
GET /api/v1/advisor/reports
POST /api/v1/advisor/reports
GET /api/v1/advisor/reports/{reportId}
```

### Notifications

```http
GET /api/v1/notifications
PATCH /api/v1/notifications/{notificationId}/read
```

### Taxonomy

```http
GET /api/v1/taxonomy/skills
GET /api/v1/taxonomy/roles
```

### Admin / Internal Collector

```http
POST /internal/api/v1/collectors/jobs/run
GET /internal/api/v1/collectors/jobs/runs/{runId}
```

## 6. Pagination

Use cursor pagination for jobs, matches, and reports.

Request:

```http
GET /api/jobs?keyword=backend&size=20&cursor=abc123
```

Response:

```json
{
  "items": [],
  "nextCursor": "xyz456",
  "hasNext": true
}
```

Cursor encodes a small JSON payload, Base64-URL encoded (no padding):

```json
{
  "lastId": "job_001",
  "lastScore": 87.5,
  "direction": "NEXT"
}
```

Encoding/decoding:

```java
public class CursorEncoder {
    public static String encode(String lastId, double lastScore) {
        String json = "{\"lastId\":\"" + lastId + "\",\"lastScore\":" + lastScore + ",\"direction\":\"NEXT\"}";
        return Base64.getUrlEncoder().withoutPadding().encodeToString(json.getBytes(StandardCharsets.UTF_8));
    }
    public static CursorPayload decode(String cursor) {
        byte[] bytes = Base64.getUrlDecoder().decode(cursor);
        return objectMapper.readValue(bytes, CursorPayload.class);
    }
}
```

Rules:
- Cursor is opaque to the client — never document its internal format in API docs.
- Return `null` cursor when there is no next page.
- Ignore unrecognized cursor fields instead of throwing.
- Use `lastId` as tie-breaker when `lastScore` is equal.

## 7. Standard Response

See `docs/specs/16_Security_And_JWT_Spec.md` section 1 for the canonical `ApiResponse<T>` structure.

Summary:

```json
{
  "status": "SUCCESS",
  "code": "S000",
  "message": "요청이 처리되었습니다.",
  "data": {},
  "traceId": "trace_123"
}
```

Error:

```json
{
  "status": "ERROR",
  "code": "JOB_NOT_FOUND",
  "message": "존재하지 않는 공고입니다.",
  "data": null,
  "traceId": "trace_123"
}
```

> NOTE: `details` field shown in earlier drafts is removed. All error info goes in `message`. Do not expose stack traces or internal class names in responses.

## 8. Error Code Policy

All codes use the `ErrorCode(code, message, HttpStatus)` constructor defined in spec 16.
See `docs/specs/08_Backend_Class_Blueprint.md` §1 for the authoritative enum definition.

### Common

| ErrorCode | Code | HTTP Status |
|---|---|---|
| SUCCESS | S000 | 200 |
| INVALID_REQUEST | E001 | 400 |
| UNAUTHORIZED | E002 | 401 |
| FORBIDDEN | E003 | 403 |
| RESOURCE_NOT_FOUND | E004 | 404 |
| INTERNAL_SERVER_ERROR | E999 | 500 |
| EXTERNAL_API_FAILED | E502 | 502 |

### Candidate / Resume

| ErrorCode | Code | HTTP Status |
|---|---|---|
| CANDIDATE_NOT_FOUND | C001 | 404 |
| RESUME_NOT_FOUND | C002 | 404 |
| INVALID_RESUME_STATUS | C003 | 422 |
| INVALID_RESUME_FORMAT | C004 | 400 |
| RESUME_TOO_LARGE | C005 | 400 |
| FILE_STORAGE_FAILED | C006 | 500 |
| CANDIDATE_GRAPH_SOURCE_REQUIRED | C007 | 422 |
| RESUME_ANALYSIS_FAILED | C008 | 422 |

### GitHub

| ErrorCode | Code | HTTP Status |
|---|---|---|
| GITHUB_NOT_CONNECTED | G001 | 404 |
| GITHUB_SYNC_NOT_FOUND | G002 | 404 |
| GITHUB_SYNC_FAILED | G003 | 422 |

### Job / Collector

| ErrorCode | Code | HTTP Status |
|---|---|---|
| JOB_NOT_FOUND | J001 | 404 |
| JOB_SOURCE_NOT_SUPPORTED | J002 | 400 |
| JOB_COLLECTION_FAILED | J003 | 502 |
| JOB_NORMALIZATION_FAILED | J004 | 422 |

### Matching

| ErrorCode | Code | HTTP Status |
|---|---|---|
| MATCH_NOT_FOUND | M001 | 404 |
| CANDIDATE_GRAPH_NOT_READY | M002 | 422 |
| MATCH_CALCULATION_FAILED | M003 | 422 |

### Advisor

| ErrorCode | Code | HTTP Status |
|---|---|---|
| ADVISOR_REPORT_NOT_FOUND | A001 | 404 |
| ADVISOR_REPORT_GENERATION_FAILED | A002 | 422 |

### AI / Infrastructure

| ErrorCode | Code | HTTP Status |
|---|---|---|
| REDIS_SYNC_ERROR | SYS001 | 500 |
| AI_CALL_FAILED | SYS002 | 502 |
| SOURCE_RATE_LIMITED | SYS003 | 429 |

### GlobalExceptionHandler — additional handler required

`NoResourceFoundException` (thrown by Spring MVC when no handler mapping matches the request path) must be caught explicitly to return a consistent 404 response:

```java
@ExceptionHandler(NoResourceFoundException.class)
public ResponseEntity<ApiResponse<Void>> handleNoResourceFound(NoResourceFoundException e) {
    log.warn("No resource found - path={} traceId={}", e.getResourcePath(), MDC.get("traceId"));
    return ResponseEntity.status(HttpStatus.NOT_FOUND)
        .body(ApiResponse.error(ErrorCode.RESOURCE_NOT_FOUND, MDC.get("traceId")));
}
```

Without this handler, unmatched paths fall to the catch-all and return `INTERNAL_SERVER_ERROR`.

`MethodArgumentTypeMismatchException` (thrown when a path variable or query parameter cannot be converted to the target type) must return `INVALID_REQUEST` (E001, 400):

```java
@ExceptionHandler(MethodArgumentTypeMismatchException.class)
public ResponseEntity<ApiResponse<Void>> handleTypeMismatch(MethodArgumentTypeMismatchException e) {
    log.warn("Type mismatch - param={} value={} traceId={}", e.getName(), e.getValue(), MDC.get("traceId"));
    return ResponseEntity.status(HttpStatus.BAD_REQUEST)
        .body(ApiResponse.error(ErrorCode.INVALID_REQUEST, MDC.get("traceId")));
}
```

`MaxUploadSizeExceededException` (thrown by Spring before the controller) must be caught explicitly:

```java
@ExceptionHandler(MaxUploadSizeExceededException.class)
public ResponseEntity<ApiResponse<Void>> handleMaxUploadSize(MaxUploadSizeExceededException e) {
    log.warn("File too large - traceId={}", MDC.get("traceId"));
    return ResponseEntity.status(HttpStatus.BAD_REQUEST)
        .body(ApiResponse.error(ErrorCode.RESUME_TOO_LARGE, MDC.get("traceId")));
}
```

Without this handler, oversized uploads fall to the catch-all and return `INTERNAL_SERVER_ERROR`.

`AiCallException` (thrown from `global.ai` adapter) must be caught and converted before reaching `GlobalExceptionHandler`, or handled as a dedicated case:

```java
@ExceptionHandler(AiCallException.class)
public ResponseEntity<ApiResponse<Void>> handleAiCallFailed(AiCallException e) {
    log.error("[{}] AI call failed - traceId={}", ErrorCode.AI_CALL_FAILED.getCode(), MDC.get("traceId"), e);
    return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
        .body(ApiResponse.error(ErrorCode.AI_CALL_FAILED, MDC.get("traceId")));
}
```

## 9. Security

### Authentication

- JWT access token.
- Refresh token rotation.
- OAuth for GitHub.

### Authorization

Users can only access:

- Their own candidate profile.
- Their own resumes.
- Their own GitHub profile.
- Their own matches and advisor reports.

Jobs are globally readable after authentication.

### Secrets

- GitHub OAuth token encrypted at rest.
- AI provider API key managed by environment variable or secret manager.
- Resume files private by default.

## 10. Application Services

### CandidateApplicationService

Use cases:

- Get candidate profile.
- Update preferences.
- Get Candidate Graph.

### ResumeApplicationService

Use cases:

- Upload resume.
- Start analysis.
- Get analysis result.
- Delete resume.

### GithubApplicationService

Use cases:

- Connect GitHub.
- Sync repositories.
- Analyze repositories.

### JobApplicationService

Use cases:

- Search jobs.
- Get job detail.
- Save job.
- Track apply click.

### MatchApplicationService

Use cases:

- Recalculate matches.
- Get recommended jobs.
- Explain match.

### AdvisorApplicationService

Use cases:

- Generate dashboard.
- Generate advisor report.
- Get market insights.

## 11. Domain Service Examples

### MatchCalculator

Responsibilities:

- Calculate skill score.
- Calculate evidence score.
- Calculate preference score.
- Build score breakdown.

Not responsible for:

- Loading Candidate from MongoDB.
- Calling AI provider.
- Formatting HTTP response.

### JobNormalizer

Responsibilities:

- Convert raw job into normalized job.
- Classify role.
- Extract required and preferred skills.
- Validate apply URL.

Not responsible for:

- Crawling external websites.
- Saving documents.

## 12. Eventing

Start with Spring application events or a Redis-backed lightweight queue. Move to Kafka only when volume requires it.

Events:

```text
ResumeUploadedEvent
ResumeAnalyzedEvent
GithubSyncedEvent
CandidateGraphUpdatedEvent
RawJobCollectedEvent
JobNormalizedEvent
MatchCalculatedEvent
AdvisorReportGeneratedEvent
```

## 13. Testing Strategy

### Unit Tests

Mandatory for:

- MatchCalculator
- SkillMatchScorer
- EvidenceMatchScorer
- JobNormalizer
- CandidateProfileBuilder
- Error code mapping

### Integration Tests

Mandatory for:

- MongoDB repository queries.
- Cursor pagination.
- Job search filters.
- Resume upload API.
- GitHub sync API with mocked client.

### Contract Tests

Recommended for:

- External job source clients.
- AI provider adapter.
- GitHub API adapter.

### TDD Priority

1. Domain services.
2. Application service use cases.
3. API controller contracts.
4. Infrastructure adapters.

## 14. Development Order

1. Common error response and pagination.
2. Candidate and resume upload.
3. Resume analysis stub.
4. Candidate Graph schema.
5. Job schema and search API.
6. Greenhouse and Lever collectors.
7. Job normalizer.
8. MatchCalculator.
9. Recommended jobs API.
10. Advisor dashboard API.

## 15. Detailed API Contracts

### POST /api/candidates/me/resumes

Uploads a resume PDF.

Request:

```http
Content-Type: multipart/form-data
Authorization: Bearer <token>
```

Parts:

```text
file: resume.pdf
```

Response:

```json
{
  "data": {
    "resumeId": "resume_001",
    "status": "UPLOADED",
    "analysisQueued": true
  },
  "traceId": "trace_001"
}
```

Errors:

- INVALID_RESUME_FORMAT
- RESUME_TOO_LARGE
- UNAUTHORIZED

### GET /api/resumes/{resumeId}/analysis

Returns resume analysis result.

Response:

```json
{
  "data": {
    "resumeId": "resume_001",
    "status": "ANALYZED",
    "skills": [],
    "projects": [],
    "experience": [],
    "education": [],
    "warnings": []
  },
  "traceId": "trace_001"
}
```

### POST /api/github/connect

Connects GitHub OAuth result or public username.

Request:

```json
{
  "mode": "OAUTH",
  "code": "github_oauth_code"
}
```

Alternative:

```json
{
  "mode": "PUBLIC_USERNAME",
  "username": "octocat"
}
```

Response:

```json
{
  "data": {
    "githubProfileId": "github_profile_001",
    "username": "octocat",
    "connectedByOAuth": true
  },
  "traceId": "trace_001"
}
```

### POST /api/github/sync

Starts repository sync.

Request:

```json
{
  "force": false
}
```

Response:

```json
{
  "data": {
    "syncId": "github_sync_001",
    "status": "QUEUED"
  },
  "traceId": "trace_001"
}
```

### GET /api/jobs

Search jobs.

Query parameters:

```text
keyword
country
roleCategory
employmentType
remoteType
experienceLevel
source
skill
size
cursor
sort
```

Response:

```json
{
  "data": {
    "items": [
      {
        "jobId": "job_001",
        "title": "Backend Engineer",
        "companyName": "Example Inc.",
        "country": "US",
        "remoteType": "REMOTE",
        "employmentType": "FULL_TIME",
        "source": "GREENHOUSE",
        "matchScore": 87,
        "hasApplyLink": true
      }
    ],
    "nextCursor": "eyJsYXN0SWQiOiJqb2JfMDAxIiwibGFzdFNjb3JlIjo4Ny41LCJkaXJlY3Rpb24iOiJORVhUIn0",
    "hasNext": true
  },
  "traceId": "trace_001"
}
```

### GET /api/jobs/{jobId}

Returns job detail and candidate-specific match if authenticated.

Response:

```json
{
  "data": {
    "jobId": "job_001",
    "title": "Backend Engineer",
    "description": "string",
    "company": {},
    "requiredSkills": [],
    "preferredSkills": [],
    "applyUrl": "https://example.com/apply",
    "match": {
      "score": 87,
      "matchedSkills": [],
      "missingSkills": [],
      "explanation": "string"
    }
  },
  "traceId": "trace_001"
}
```

### GET /api/advisor/dashboard

Returns cached or generated advisor dashboard.

Response:

```json
{
  "data": {
    "candidateGraphStatus": "READY",
    "summary": "string",
    "newJobsFound": 42,
    "strongMatches": 7,
    "applyNow": 3,
    "topRecommendations": [],
    "skillGaps": [],
    "nextActions": []
  },
  "traceId": "trace_001"
}
```

## 16. Command and Query Separation

Use separate application methods for commands and queries.

Commands:

```text
UploadResumeCommand
AnalyzeResumeCommand
ConnectGithubCommand
SyncGithubCommand
RunJobCollectionCommand
NormalizeJobCommand
RecalculateMatchesCommand
GenerateAdvisorReportCommand
```

Queries:

```text
GetCandidateGraphQuery
SearchJobsQuery
GetJobDetailQuery
GetRecommendedJobsQuery
GetAdvisorDashboardQuery
```

This does not require full CQRS infrastructure. It is a naming and responsibility discipline.

## 17. DTO Policy

Do not expose domain entities directly from controllers.

DTO types:

```text
Request DTO
Response DTO
Command
Query
Result
Document
Domain Model
```

Mapping direction:

```text
Request DTO -> Command -> Domain
Domain -> Result -> Response DTO
```

## 18. Validation Policy

Use Bean Validation for request-level validation.

Use domain validation for business invariants.

Examples:

- File size is application validation.
- PDF-only rule is application validation.
- Skill confidence range is domain validation.
- Candidate ownership is authorization/application validation.
- Match score range is domain validation.

## 19. Repository Policy

Domain should depend on repository interfaces, not MongoDB classes.

Example:

```java
public interface CandidateRepository {
    Optional<Candidate> findById(CandidateId id);
    Optional<Candidate> findByUserId(UserId userId);
    Candidate save(Candidate candidate);
}
```

Mongo implementation:

```text
candidate.infrastructure.MongoCandidateRepository
```

## 20. Transaction and Consistency

MongoDB multi-document transactions can be used, but the MVP should avoid unnecessary transaction complexity.

Recommended pattern:

- Save core aggregate state first.
- Publish event after successful save.
- Process async workloads idempotently.
- Use status fields for long-running workflows.

Example:

```text
Resume upload:
1. Store file.
2. Save Resume(status=UPLOADED).
3. Publish ResumeUploadedEvent.
4. Worker updates Resume(status=ANALYZED or FAILED).
```

## 21. Idempotency

Required for:

- Resume analysis retry.
- GitHub sync.
- Job collection.
- Job normalization.
- Match recalculation.
- Advisor generation.

Idempotency keys:

```text
resumeId + analysisVersion
githubRepoId + analysisHash
source + sourceJobId + contentHash
candidateGraphId + jobId + calculatorVersion
candidateGraphId + reportDate
```

## 22. Background Worker Design

Initial implementation can run workers inside the same Spring Boot application.

Worker responsibilities:

- Consume queue item.
- Load current state.
- Check idempotency.
- Execute use case.
- Save result.
- Publish next event.
- Retry transient failures.

Retry policy:

```text
Transient external failure: retry 3 times with backoff.
Validation failure: no retry.
AI malformed output: retry 1 time with stricter prompt.
Rate limit: retry after provider reset time.
```

## 23. API Test Examples

### Resume Upload

Test cases:

- Upload PDF returns 200 and queued analysis.
- Upload PNG returns 400 INVALID_RESUME_FORMAT.
- Unauthenticated upload returns 401.
- Oversized PDF returns 400 RESUME_TOO_LARGE.

### Job Search

Test cases:

- Search by keyword returns active jobs only.
- Country filter excludes other countries.
- Cursor pagination returns stable next page.
- Search includes match score when Candidate Graph exists.

### Advisor Dashboard

Test cases:

- Incomplete graph returns setup guidance.
- Ready graph returns summary and recommendations.
- Cached dashboard is returned when not stale.
- Stale dashboard triggers regeneration.

## 24. Application Configuration (application.yml)

The canonical property structure. Do not invent property paths — add new ones here.

```yaml
spring:
  application:
    name: careeros
  data:
    mongodb:
      uri: ${MONGODB_URI}
      database: careeros
  datasource:
    url: ${POSTGRES_URL}
    username: ${POSTGRES_USER}
    password: ${POSTGRES_PASSWORD}
  jpa:
    hibernate:
      ddl-auto: validate
    open-in-view: false
  redis:
    host: ${REDIS_HOST:localhost}
    port: ${REDIS_PORT:6379}
  servlet:
    multipart:
      max-file-size: 10MB
      max-request-size: 12MB

app:
  security:
    enabled: true           # set false in dev to bypass JWT, use X-User-Id header
  jwt:
    secret: ${JWT_SECRET}   # must be ≥32 bytes, enforced at startup
    access-token-expiry: 3600     # seconds (1h)
    refresh-token-expiry: 604800  # seconds (7d)
  ai:
    provider: openai        # openai | anthropic
    api-key: ${AI_API_KEY}
    model:
      extraction: gpt-4o-mini   # resume extraction and job normalization
      advisor: gpt-4o           # advisor report and market insights
      embedding: text-embedding-3-small
    embedding-dimensions: 1536
    timeout-seconds: 30
    max-retries: 2
  queue:
    resume-analysis: queue:resume-analysis      # Redis list key for resume analysis worker
    job-normalization: queue:job-normalization  # Redis list key for job normalization worker
  storage:
    type: local             # local | s3
    local-base-path: /tmp/careeros/uploads
    s3-bucket: ${S3_BUCKET:}
    s3-region: ${AWS_REGION:ap-northeast-2}
  github:
    oauth:
      client-id: ${GITHUB_CLIENT_ID}
      client-secret: ${GITHUB_CLIENT_SECRET}
    token-encryption-key: ${GITHUB_TOKEN_ENC_KEY}  # AES-256 key
  collector:
    scheduler:
      enabled: true
      greenhouse-cron: "0 */30 * * * *"   # every 30 min
      lever-cron: "0 */30 * * * *"
      saramin-cron: "0 */60 * * * *"
    greenhouse:
      board-tokens: ${GREENHOUSE_BOARD_TOKENS:}  # comma-separated
    saramin:
      access-key: ${SARAMIN_ACCESS_KEY:}

management:
  endpoints:
    web:
      exposure:
        include: health,info,metrics,prometheus
  endpoint:
    health:
      show-details: when-authorized

logging:
  level:
    root: INFO
    com.careeros: DEBUG
```

### Profile Overrides

**`application-local.yml`** — developer machine:

```yaml
app:
  security:
    enabled: false
  storage:
    type: local
  collector:
    scheduler:
      enabled: false   # disable scheduled runs locally

logging:
  level:
    com.careeros: DEBUG
    org.springframework.data.mongodb: DEBUG
```

**`application-prod.yml`** — production:

```yaml
app:
  security:
    enabled: true
  storage:
    type: s3

logging:
  pattern:
    console: ""        # suppress default console pattern; JSON encoder takes over
```

**`application-test.yml`** — test:

```yaml
spring:
  data:
    mongodb:
      uri: ${spring.data.mongodb.uri}   # Testcontainers sets this via @DynamicPropertySource
  datasource:
    url: jdbc:tc:postgresql:15:///careeros   # Testcontainers JDBC URL
  redis:
    host: ${redis.host}   # Testcontainers sets this

app:
  security:
    enabled: false
  ai:
    provider: mock        # or use WireMock for AI adapter
  storage:
    type: local
    local-base-path: /tmp/careeros-test
  collector:
    scheduler:
      enabled: false
```

## 25. File Storage Key Rules

`FileStorage` generates file keys according to this pattern:

```text
{domain}/{userId}/{timestamp}-{uuid}.{ext}
```

Examples:

```text
resumes/42/20260617-a1b2c3d4.pdf
github-tokens/42/encrypted.bin
```

Rules:
- `userId` is always a path segment — never allow `..` or `/` in userId.
- `timestamp` is `yyyyMMdd` format.
- `uuid` is a random UUID (first 8 chars).
- Extension is validated against an allowlist (`pdf` for resumes).
- `fileKey` is stored in the entity, not the full URL.
- Full URL is constructed by `FileStorage.getUrl(fileKey)` when needed.

`FileStorage` interface:

```java
public interface FileStorage {
    StoredFile store(Long userId, String domain, MultipartFile file);
    InputStream retrieve(String fileKey);
    void delete(String fileKey);
    String getUrl(String fileKey);  // pre-signed URL for S3, local path for dev
}
```

## 26. Test Slice Strategy

| Test type | Annotation | What's included |
|---|---|---|
| Domain unit tests | `@ExtendWith(MockitoExtension.class)` | Entity/VO/service with mocked repos |
| Controller tests | `@WebMvcTest(XxxController.class)` | Spring MVC, MockMvc, SecurityConfig disabled in test profile |
| MongoDB queries | `@DataMongoTest` + Testcontainers | Real Mongo, only data layer |
| Full integration | `@SpringBootTest` + Testcontainers | Full context, real Mongo/Redis/Postgres |
| Collector adapter | `@SpringBootTest` + WireMock | Real HTTP client, mocked external endpoint |

Testcontainers setup:

```java
@Testcontainers
public abstract class MongoIntegrationTest {
    @Container
    static MongoDBContainer mongo = new MongoDBContainer("mongo:7.0");

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry r) {
        r.add("spring.data.mongodb.uri", mongo::getReplicaSetUrl);
    }
}
```

All `@DataMongoTest` and `@SpringBootTest` MongoDB tests extend `MongoIntegrationTest`.

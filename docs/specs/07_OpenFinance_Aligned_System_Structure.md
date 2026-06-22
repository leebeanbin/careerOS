# CareerOS OpenFinance-Aligned System Structure v1.0

This document translates the existing `openFinance` architecture into CareerOS.

The user preference is explicit: CareerOS should follow the system structure of `/Users/leebeanbin/Downloads/openFinance`.

## 1. Structural Decision

CareerOS will be a modular monolith first.

The backend will use:

```text
domain/{business-domain}
global/{cross-cutting-concern}
wiki/{project-knowledge-base}
```

This is closer to `openFinance` than a pure textbook DDD package structure.

## 2. Repository Layout

Recommended final repository:

```text
careerOS
├── README.md
├── CLAUDE.md
├── Makefile
├── careerOS-backend
│   ├── CLAUDE.md
│   ├── build.gradle
│   ├── settings.gradle
│   ├── docker-compose.yml
│   └── src
│       ├── main
│       │   ├── java/com/careeros
│       │   │   ├── CareerOsApplication.java
│       │   │   ├── domain
│       │   │   └── global
│       │   └── resources
│       │       └── application.yml
│       └── test
│           ├── java/com/careeros
│           └── resources/application-test.yml
├── careerOS-frontend
│   └── later
├── wiki
│   ├── index.md
│   ├── architecture.md
│   ├── conventions.md
│   ├── extending.md
│   ├── agent-tasks.md
│   ├── backend
│   └── frontend
└── docs
    └── specs
```

## 3. Backend Domains

### user

Persistence:

- PostgreSQL

Reason:

- Identity, authentication, and account status are relational and require consistency.

Pattern:

```text
UserRepository port
UserRepositoryAdapter
JpaUserRepository
```

### candidate

Persistence:

- MongoDB for Candidate Graph.
- PostgreSQL optional for user-candidate relationship if needed.

Reason:

- Candidate Graph is document-shaped and versioned.
- Skills, projects, evidence, and preferences are nested and flexible.

Pattern:

```text
MongoCandidateGraphRepository implements CandidateGraphRepository
CandidateRepositoryAdapter if relational Candidate root is introduced
```

### resume

Persistence:

- MongoDB for analysis result metadata.
- Object storage for PDF files.

Reason:

- Analysis output is nested and schema evolves.
- File binaries should not be stored in MongoDB for MVP.

Pattern:

```text
ResumeRepository port
MongoResumeRepository
global/storage/FileStorage
```

### github

Persistence:

- MongoDB for repository analysis.
- PostgreSQL or encrypted store for OAuth token metadata.

Reason:

- Repository analysis is document-shaped.
- Tokens require stricter security handling.

Pattern:

```text
GithubProfileRepository
GithubRepositoryAnalysisRepository
GithubClient
```

### job

Persistence:

- MongoDB.

Reason:

- Job descriptions and normalized payloads vary by source.
- Atlas Search and Vector Search are central.

Pattern:

```text
JobRepository port
MongoJobRepository
RawJobRepository port
MongoRawJobRepository
```

### collector

Persistence:

- MongoDB collection_runs.

Reason:

- Collection runs are operational logs.

Pattern:

```text
JobCollector interface
GreenhouseCollector
LeverCollector
AshbyCollector
SaraminCollector
CollectionRunRepository
```

### matching

Persistence:

- MongoDB.

Reason:

- Match breakdown is document-shaped.
- Recalculation is high volume.

Pattern:

```text
MatchRepository port
MongoMatchRepository
```

### advisor

Persistence:

- MongoDB.

Reason:

- Advisor reports are generated documents.
- Report structure can evolve.

Pattern:

```text
AdvisorReportRepository port
MongoAdvisorReportRepository
```

### taxonomy

Persistence:

- MongoDB for seedable taxonomy documents.

Reason:

- Skill and role taxonomies evolve often.

Pattern:

```text
SkillTaxonomyRepository
RoleTaxonomyRepository
```

### audit

Persistence:

- MongoDB.

Reason:

- Append-only logs.

Pattern:

```text
MongoActivityLogRepository implements ActivityLogRepository
```

## 4. Global Packages

### global/common

Contains:

- ApiResponse
- CursorResponse
- PageCursor
- Date utilities

### global/exception

Contains:

- DomainException
- ErrorCode
- GlobalExceptionHandler

### global/security

Contains:

- JwtTokenProvider
- JwtAuthenticationFilter
- SecurityConfig
- UserContext
- RedisTokenRepository

Pattern follows `openFinance`.

### global/lock

Contains:

- DistributedLock
- DistributedLockAspect
- LockManager
- RedisLockManager

Use for:

- Resume analysis per candidate.
- GitHub sync per candidate.
- Collector run per source.
- Match recalculation chunks.

### global/ai

Contains provider-level infrastructure:

- AiProviderProperties
- AiClient
- OpenAiCompatibleClient
- ClaudeClient
- AiFallbackPolicy
- JsonResponseExtractor

Domain-specific AI usage stays in each domain service or adapter.

### global/storage

Contains:

- FileStorage
- LocalFileStorage
- S3FileStorage later

### global/aop

Contains:

- LoggingAspect
- PerformanceLoggingAspect if needed

## 5. Layer Rules

### Controller

Allowed dependencies:

- Service interface.
- UserContext.
- DTO classes.

Forbidden:

- Repository injection.
- AI client injection.
- MongoTemplate or EntityManager.
- Business calculation.

### ServiceImpl

Allowed dependencies:

- Repository port.
- Domain services.
- ApplicationEventPublisher.
- External adapter interfaces.

Forbidden:

- Direct controller DTO leakage into domain methods when avoidable.
- Direct Redis cache writes inside a transaction if consistency matters.
- Audit repository direct calls. Use events.

### RepositoryAdapter

Allowed:

- Persistence-specific exception mapping.
- `getByIdOrThrow`.
- Query composition.

Forbidden:

- Business decisions.
- Event publishing.

## 6. Event Rules

CareerOS should use the same event style as `openFinance`.

State-changing service methods publish events:

```text
ResumeUploadedEvent
ResumeAnalyzedEvent
GithubSyncedEvent
CandidateGraphUpdatedEvent
RawJobCollectedEvent
JobNormalizedEvent
MatchCalculatedEvent
AdvisorReportGeneratedEvent
ApplyClickedEvent
```

Rules:

- Cache updates happen in event listeners.
- Audit logs happen in event listeners.
- Heavy downstream work is queued from event listeners.
- Use `@TransactionalEventListener(AFTER_COMMIT)` when the event depends on committed DB state.

## 7. Persistence Split

CareerOS should use both PostgreSQL and MongoDB like `openFinance`, but with different domain allocation.

| Domain | DB | Reason |
|---|---|---|
| User/Auth | PostgreSQL | relational identity, constraints |
| OAuth token metadata | PostgreSQL + encrypted secret | consistency and security |
| Resume metadata/result | MongoDB | nested analysis output |
| Candidate Graph | MongoDB | flexible versioned document |
| GitHub repository analysis | MongoDB | nested code evidence |
| Raw Job | MongoDB | source payload preservation |
| Job | MongoDB | search/vector/document model |
| Match | MongoDB | high-volume score documents |
| Advisor Report | MongoDB | generated document |
| Audit | MongoDB | append-only |

## 8. AI Wiki Mode

AI behavior is not only a code concern. It must be documented as operational knowledge.

CareerOS will maintain AI usage rules under:

```text
wiki/backend/ai.md
wiki/backend/resume.md
wiki/backend/github.md
wiki/backend/job.md
wiki/backend/matching.md
wiki/backend/advisor.md
wiki/agent-tasks.md
```

Before editing prompts, provider routing, parsing, or advisor behavior, agents must read the relevant wiki page first.

## 9. Development Rule

When implementing a new CareerOS domain, copy the nearest `openFinance` pattern:

```text
PostgreSQL relational domain -> User/Budget pattern
MongoDB document domain -> Expense/Audit pattern
AI provider domain -> Insight pattern
Strategy adapter domain -> SmsParser pattern
Event-driven side effect -> Expense/Budget cache pattern
```

CareerOS-specific mapping:

```text
JobCollector -> SmsParser strategy pattern
AiProvider -> Insight provider abstraction pattern
CandidateGraph -> Mongo Expense/Audit persistence pattern
Resume/GitHub analysis events -> Expense event listener pattern
```

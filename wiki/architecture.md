# CareerOS Architecture

CareerOS is a Spring Boot 3.3 Modular Monolith with 14 domains decoupled via Spring ApplicationEvents.

```mermaid
graph TB
    subgraph Client["Client"]
        WEB[Web Frontend<br/>:5173]
        DINOBOT[dinobot<br/>Discord Bot<br/>:8001]
    end

    subgraph CareerOS["CareerOS :8080"]
        direction TB
        subgraph API["REST API Layer"]
            AUTH_C[AuthController]
            USER_C[UserController]
            RESUME_C[ResumeController]
            GITHUB_C[GithubController]
            JOB_C[JobController]
            MATCH_C[MatchController]
            ADVISOR_C[AdvisorController]
            NOTIF_C[NotificationController]
            CAND_C[CandidateController]
        end

        subgraph GLOBAL["global/"]
            SEC[Security<br/>JwtAuthFilter]
            AOP[LoggingAspect<br/>PII Masking]
            AI_HARNESS[AI Harness Engine<br/>AgentPlanner/WorkflowEngine]
            OUTBOUND[NotificationChannelRouter<br/>Discord / Telegram]
        end

        subgraph WORKERS["Async Workers (@Scheduled)"]
            W1[ResumeAnalysisWorker]
            W2[GithubSyncWorker]
            W3[JobNormalizationWorker]
            W4[MatchRecalculationWorker]
            W5[AdvisorReportWorker]
        end
    end

    subgraph INFRA["Infrastructure"]
        PG[(PostgreSQL 15<br/>users)]
        MONGO[(MongoDB 7.0<br/>22 Collections)]
        REDIS[(Redis 7.2<br/>Cache / Queue / Lock)]
        S3[(AWS S3<br/>Resume PDFs)]
        BEANLLM[beanllm<br/>AI Proxy :8002]
    end

    WEB -- "HTTPS / REST" --> CareerOS
    DINOBOT -- "Webhook POST" --> CareerOS
    CareerOS -- "POST /ai/complete<br/>POST /ai/embed" --> BEANLLM
    BEANLLM -- "OpenAI API" --> OPENAI[(OpenAI)]
    CareerOS --> PG
    CareerOS --> MONGO
    CareerOS --> REDIS
    CareerOS --> S3
    CareerOS -- "POST /careeros/jobs/daily" --> DINOBOT
```

![ERD](../docs/assets/erd-visual.png)

## Async Event Flow

```mermaid
flowchart TD
    SIGNUP[Sign-up] -->|UserCreatedEvent| CG_INIT[Initialize CandidateGraph]

    RESUME_UP[Upload Resume] -->|ResumeUploadedEvent| ANALYSIS_Q[Analysis Queue]
    ANALYSIS_Q --> RESUME_AI[AI Analysis]
    RESUME_AI -->|ResumeAnalyzedEvent| REBUILD1[Rebuild CandidateGraph]

    GITHUB_CON[Connect GitHub] -->|GithubConnectedEvent| SYNC_Q[Sync Queue]
    GITHUB_SYNC[GitHub Sync] -->|GithubSyncedEvent| REBUILD2[Rebuild CandidateGraph]

    REBUILD1 -->|CandidateGraphUpdatedEvent| MATCH_STALE[Mark Match STALE]
    REBUILD2 -->|CandidateGraphUpdatedEvent| MATCH_STALE
    MATCH_STALE --> MATCH_Q[Recalculation Queue]

    JOB_COLLECT[Collect Jobs] -->|RawJobCollectedEvent| NORM_Q[Normalization Queue]
    NORM_Q --> JOB_AI[AI Normalization + Embedding]
    JOB_AI -->|JobNormalizedEvent| MATCH_STALE2[Mark Related Matches STALE]
    MATCH_STALE2 --> MATCH_Q

    MATCH_Q --> CALC[Calculate Score<br/>MatchCalculator]
    CALC -->|MatchCalculatedEvent| CACHE_EVICT[Evict Match Cache]
    CALC -->|StrongMatchFoundEvent| NOTIF[Create In-app Notification]
    CALC -->|AdvisorReportRequestedEvent| ADVISOR_Q[Advisor Queue]

    ADVISOR_Q --> ADVISOR_AI[AI Advisor Report<br/>+ Rule-based Fallback]
    ADVISOR_AI -->|AdvisorReportGeneratedEvent| ADVISOR_CACHE[Update Advisor Cache]
    ADVISOR_AI -->|AdvisorReportGeneratedEvent| NOTIF2[Weekly Report Notification]
```

## Queue + Worker Architecture

```mermaid
graph LR
    subgraph "Event Listeners (AFTER_COMMIT)"
        EL1[ResumeEventListener] -->|LPUSH| Q1[queue:resume-analysis]
        EL2[GithubEventListener] -->|LPUSH| Q2[queue:github-sync]
        EL3[JobEventListener] -->|LPUSH| Q3[queue:job-normalization]
        EL4[MatchEventListener] -->|LPUSH| Q4[queue:match-recalculation]
        EL5[AdvisorEventListener] -->|LPUSH| Q5[queue:advisor-report]
    end

    subgraph "Workers (@Scheduled fixedDelay)"
        Q1 -->|RPOP| W1[ResumeAnalysisWorker<br/>1000ms]
        Q2 -->|RPOP| W2[GithubSyncWorker<br/>1000ms]
        Q3 -->|RPOP| W3[JobNormalizationWorker<br/>500ms]
        Q4 -->|RPOP| W4[MatchRecalculationWorker<br/>2000ms]
        Q5 -->|RPOP| W5[AdvisorReportWorker]
    end
```

## Backend Layout

```text
com.careeros
├── domain
│   ├── user
│   ├── resume
│   ├── candidate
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
    ├── exception
    ├── security
    ├── lock
    ├── ai
    ├── storage
    ├── aop
    └── config
```

## Layer Rule

```text
Controller
  -> Service interface
  -> ServiceImpl
  -> Repository port
  -> RepositoryAdapter or MongoRepository
```

## Data Flow

```text
ResumeUploadedEvent
  -> Resume analysis
  -> ResumeAnalyzedEvent
  -> CandidateGraphUpdatedEvent
  -> Match recalculation
  -> Advisor refresh
```

```text
JobCollectionScheduler
  -> JobCollector strategy
  -> RawJob
  -> JobNormalizer
  -> JobNormalizedEvent
  -> Match recalculation
```

## Persistence Split

| Domain | Storage |
|---|---|
| User/Auth | PostgreSQL |
| Resume analysis | MongoDB + file storage |
| Candidate Graph | MongoDB |
| GitHub analysis | MongoDB |
| Raw Jobs / Jobs | MongoDB |
| Matches | MongoDB |
| Advisor Reports | MongoDB |
| Audit | MongoDB |
| Cache/Queue/Lock | Redis |

## Event Listener Pattern

Event listeners use `@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)`.

Rules:
- Cache invalidation happens in event listeners, never inside transactions.
- Audit writes happen in event listeners.
- Event listeners must never throw exceptions to the caller — always catch and log.

Example:

```java
@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
public void handleCandidateGraphUpdated(CandidateGraphUpdatedEvent event) {
    try {
        redisAdvisorCacheRepository.invalidate(event.getUserId());
    } catch (Exception e) {
        log.error("Advisor cache invalidation failed for user: {}", event.getUserId(), e);
    }
}
```

## Redis Cache Pattern

Redis cache repositories follow this pattern:
- Key schema: `{domain}:user:{userId}:{scope}`
- TTL defined per repository as a constant
- `invalidate()` clears on state change events (in `@TransactionalEventListener(AFTER_COMMIT)`, never inside `@Transactional`)

Domains using Redis cache:
- `RedisAdvisorCacheRepository` — advisor dashboard, TTL 1h
- `RedisMatchCacheRepository` — top match scores per user, TTL 30m
- `RedisTokenRepository` — JWT tokens (in global.security)

## Worker / Queue Architecture

Long-running and async workloads run inside the same Spring Boot application via `@Scheduled` workers + Redis queue.

```text
Event listener (AFTER_COMMIT)
  -> enqueue message to Redis queue (LPUSH)

Worker class (@Scheduled, fixedDelay = 500ms)
  -> poll Redis queue (RPOP)
  -> restore MDC from message.traceId
  -> execute service method
  -> catch-log-never-rethrow
```

Workers per domain:

| Worker | Queue | Triggers |
|---|---|---|
| ResumeAnalysisWorker | queue:resume-analysis | ResumeUploadedEvent |
| GithubSyncWorker | queue:github-sync | GithubConnectedEvent |
| JobNormalizationWorker | queue:job-normalization | RawJobCollectedEvent |
| MatchRecalculationWorker | queue:match-recalculation | CandidateGraphUpdatedEvent, JobNormalizedEvent |
| AdvisorReportWorker | queue:advisor-report | AdvisorReportRequestedEvent (from POST /advisor/reports) |

`RedisQueueConsumer` lives in `global/common/`. Uses `RPOP` (MVP) — upgrade to `RPOPLPUSH` for at-least-once when reliability matters.

### MDC propagation

MDC carries two keys across the full request-to-worker chain:

| Key | Value | Set by |
|---|---|---|
| `traceId` | UUID generated per request (or taken from incoming `X-Trace-Id` HTTP header) | `JwtAuthenticationFilter` |
| `userId` | Authenticated user id as string | `JwtAuthenticationFilter` |

When the event listener enqueues a message it serialises both keys into the queue message payload:

```java
// in the event listener, before LPUSH
WorkerMessage message = WorkerMessage.builder()
    .payload(payload)
    .traceId(MDC.get("traceId"))
    .userId(MDC.get("userId"))
    .build();
```

The worker restores MDC before executing business logic and clears it afterwards:

```java
// in the worker poll loop
try {
    MDC.put("traceId", message.traceId());
    MDC.put("userId", String.valueOf(message.userId()));
    // ... execute service method
} finally {
    MDC.clear();
}
```

This ensures that log lines produced inside async workers carry the same trace context as the originating HTTP request.

See `docs/backend/architecture/system-overview.md` for full class definitions.

## Key Decisions

1. Candidate Graph is the core product asset.
2. Job collection is a strategy pattern — each board (Greenhouse, Lever, Saramin) is a pluggable collector.
3. AI provider abstraction via beanllm — swap models without touching domain logic.
4. Events decouple expensive or secondary work.
5. Wiki pages are required context for AI and developers.
6. `MongoJobRepositoryCustom + MongoJobRepositoryCustomImpl` for Atlas Search.
7. Every repository port defines `getByIdOrThrow()` that throws `DomainException`.
8. Async workloads use `@Scheduled` workers + Redis RPOP queue — NOT Kafka (deferred until volume requires it).

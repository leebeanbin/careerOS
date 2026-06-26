# CareerOS Architecture

CareerOS follows the `openFinance` modular monolith style.

![System Architecture](../docs/backend/architecture/system-architecture.png)

![ERD](../docs/backend/database/erd-visual.png)

## Async Event Flow

![Async Event Flow](../docs/backend/architecture/event-flow.png)

## Queue + Worker Architecture

![Queue + Worker Architecture](../docs/backend/architecture/queue-architecture.png)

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

Event listeners use `@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)` — the same as `openFinance` ExpenseEventListener.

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

Redis cache repositories follow the `RedisBudgetCacheRepository` pattern from openFinance:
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

See `docs/specs/08_Backend_Class_Blueprint.md` section 15 for full class definitions.

## Key Decisions

1. Candidate Graph is the core product asset.
2. Job collection is a strategy pattern like `openFinance` SMS parsers.
3. AI provider abstraction follows `openFinance` Insight.
4. Events decouple expensive or secondary work.
5. Wiki pages are required context for AI and developers.
6. `MongoJobRepositoryCustom + MongoJobRepositoryCustomImpl` for Atlas Search (mirrors `MongoExpenseRepositoryCustom` pattern).
7. Every repository port defines `getByIdOrThrow()` that throws `DomainException`.
8. Async workloads use `@Scheduled` workers + Redis RPOP queue — NOT Kafka (deferred until volume requires it).

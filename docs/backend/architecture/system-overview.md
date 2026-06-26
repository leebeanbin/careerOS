# CareerOS Backend Architecture Overview

🌐 **English** | [한국어](./system-overview.ko.md)

## 1. Overall System Configuration

![System Architecture Diagram](../../assets/system-architecture.png)

CareerOS is a **Modular Monolith based on Spring Boot 3.3**.  
It separates domains into packages inside a single application process and loosely couples domains via **Spring ApplicationEvents**.

> [!IMPORTANT]
> **Domain Boundaries & Decoupling**: Under Modular Monolith guidelines, direct injection of service beans belonging to other domains and cross-domain SQL joins are prohibited. Domain boundaries must only communicate by publishing and consuming `ApplicationEvent` records.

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

---

## 2. Layered Architecture

All domains follow the same layered structure.

```
domain/{domain}/
  controller/    — @RestController, @RequestMapping, HTTP ↔ DTO translation
  service/       — Business logic interfaces (XxxService)
  service/impl/  — Implementations (XxxServiceImpl)
  repository/    — Port interfaces (XxxRepository)
  repository/    — Adapters (MongoXxxRepository, JpaXxxRepository)
  entity/        — Domain objects (@Document, @Entity)
  dto/           — Request / Response DTOs (Java records)
  event/         — Domain events (Java records)

global/
  common/        — ApiResponse, CursorResponse, CursorEncoder, EnumUtils
  security/      — JwtAuthenticationFilter, JwtTokenProvider, RedisTokenRepository
  exception/     — GlobalExceptionHandler, DomainException, ErrorCode
  lock/          — @DistributedLock, LockManager (Redis Lua)
  ai/            — AiClient, EmbeddingClient, AiStructuredExtractor, Harness Engine
  storage/       — FileStorage (local / S3)
  aop/           — LoggingAspect (PII masking)
  config/        — SecurityConfig, DataInitializer, AsyncConfig
  outbound/      — NotificationChannelRouter, DiscordWebhookChannel
```

### Dependency Rules

```
Controller → Service → Repository → Entity
                    ↘ (External Services: AiClient, FileStorage, RedisQueueConsumer)

Global module must not depend on Domain modules.
Domain modules must not depend directly on other Domain modules (decoupled via Events).
```

---

## 3. Authentication Flow (JWT Rotation)

```mermaid
sequenceDiagram
    participant C as Client
    participant F as JwtAuthFilter
    participant AC as AuthController
    participant AS as AuthService
    participant R as RedisTokenRepository
 
    Note over C,R: Sign-up / Login
    C->>AC: POST /api/v1/auth/login {email, password}
    AC->>AS: login(email, password)
    AS->>AS: BCrypt.verify(password, hash)
    AS->>R: saveRefreshToken(userId, uuid)
    AS->>R: saveAccessToken(userId, jwt)
    AS-->>AC: {accessToken, userId}
    AC-->>C: 200 {accessToken} + Set-Cookie: refreshToken(httpOnly)

    Note over C,R: API Request
    C->>F: GET /api/v1/users/me + Authorization: Bearer {jwt}
    F->>F: JwtTokenProvider.validateToken(jwt)
    F->>F: extractUserId(jwt) → SecurityContext configured
    F-->>C: Inject X-User-Id header and route to Controller

    Note over C,R: Token Rotation
    C->>AC: POST /api/v1/auth/reissue + Cookie: refreshToken
    AC->>AS: reissue(refreshToken)
    AS->>R: findUserIdByRefreshToken(token)
    AS->>R: isRefreshTokenValid(userId, token)
    AS->>R: deleteRefreshToken(userId)
    AS->>R: saveRefreshToken(userId, newUuid)
    AS-->>AC: {newAccessToken}
    AC-->>C: 200 {newAccessToken} + Set-Cookie: newRefreshToken

    Note over C,R: Logout
    C->>AC: POST /api/v1/auth/logout
    AC->>AS: logout(userId)
    AS->>R: deleteAll(userId)
    AC-->>C: 200 + Set-Cookie: refreshToken(maxAge=0)
```

**Security Rules:**
- `accessToken`: JWT (1h TTL), cached in Redis (`access:{userId}`).
- `refreshToken`: UUID (7d TTL), stored in httpOnly Cookie + Redis (`refresh:{token}`).
- Reissue attempt using old/revoked `refreshToken` after logout → Redis key missing → `401 Unauthorized`.
- `/actuator/**`, `/internal/**` → Allowed only from localhost IP (`hasIpAddress`).

> [!IMPORTANT]
> **Token Blacklist & Whitelist Validation**: `JwtAuthenticationFilter` not only validates JWT signatures but also checks for the existence of the `access:{userId}` whitelist key in Redis. When a user logs out, their token entry is deleted immediately, rendering the token unusable even if it has not reached its cryptographic expiration time.

---

## 4. Resume Analysis Flow

```mermaid
sequenceDiagram
    participant C as Client
    participant RC as ResumeController
    participant RS as ResumeService
    participant FS as FileStorage
    participant EL as ResumeEventListener
    participant Q as Redis Queue
    participant W as ResumeAnalysisWorker
    participant AI as AiStructuredExtractor
 
    C->>RC: POST /api/v1/resumes (multipart PDF)
    RC->>RS: uploadResume(userId, file)
    RS->>RS: validateFile (size≤10MB, PDF)
    RS->>FS: store(userId, bytes) → storagePath
    RS->>RS: Resume.create() → save (status=UPLOADED)
    RS->>RS: publishEvent(ResumeUploadedEvent)
    RS-->>RC: 201 {resumeId, status=UPLOADED}

    Note over EL,W: Async (AFTER_COMMIT)
    EL->>Q: LPUSH queue:resume-analysis {resumeId, userId, traceId}

    W->>Q: RPOP queue:resume-analysis
    W->>RS: analyze(userId, resumeId)
    RS->>RS: @DistributedLock(lock:resume-analysis:{userId}:{resumeId})
    RS->>RS: resume.startAnalysis() (status=ANALYZING)
    RS->>FS: retrieve(storagePath) → bytes
    RS->>RS: PdfTextExtractor.extract(bytes)
    alt Text Extraction Failed
        RS->>RS: OcrTextExtractor.extract(bytes) [Fallback]
    end
    RS->>AI: analyzeResume(text) → ResumeAnalysisResult
    RS->>RS: ResumeAnalysisValidator.validate(result)
    RS->>RS: resume.markAnalyzed(result) (status=ANALYZED)
    RS->>RS: publishEvent(ResumeAnalyzedEvent)

    Note over W,AI: Event Chain (AFTER_COMMIT)
    RS->>RS: CandidateGraphBuilder.rebuild(userId)
    RS->>RS: publishEvent(CandidateGraphUpdatedEvent)
    RS->>RS: MatchEventListener → Queue Recalculation
```

---

## 5. AI Processing Flow

```mermaid
sequenceDiagram
    participant S as Service
    participant AE as AiStructuredExtractorImpl
    participant AC as AiClient (BeanllmAiClient)
    participant JP as AiJsonParser
    participant AS as AuditService

    S->>AE: analyzeResume(text)
    loop retry (max=2)
        AE->>AC: call(model, systemPrompt, content)
        AC->>AC: POST {beanllm-url}/ai/complete
        alt Success
            AC-->>AE: {content, tokens_used}
            AE->>JP: parse(rawJson) → ResumeAnalysisResult
            JP->>JP: strip markdown fences
            JP->>JP: ObjectMapper(lenient) deserialize
            alt INVALID_JSON
                AE->>AE: Retry (inject stricter JSON constraints in prompt)
            end
        else RATE_LIMIT
            AE->>AE: exponential backoff → Retry
        else TIMEOUT / PROVIDER_ERROR
            AE->>AE: Retry
        end
        AE->>AS: recordAiCall(history) [swallow exceptions]
    end
    alt All Retries Failed
        AE-->>S: throw DomainException(RESUME_ANALYSIS_FAILED)
    else Success
        AE-->>S: ResumeAnalysisResult
    end
```

**AI Model Routing Policies:**

| Use-case | Model | Config Key |
|-----------|------|---------|
| Resume Parsing | gpt-4o-mini | `app.ai.model.extraction` |
| Advisor Report | gpt-4o | `app.ai.model.advisor` |
| Digest Narrative | gpt-4o | `app.harness.model-map.generate-narrative` |
| Embeddings | text-embedding-3-small | `app.ai.model.embedding` |

---

## 6. Worker & Queue Architecture

All async workloads are processed using the **Redis LPUSH/RPOP queue pattern**.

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

**MDC Propagation:**
- Upon HTTP requests, `JwtAuthFilter` configures `traceId` (UUID) and `userId` in the log MDC.
- When an event listener enqueues, it serializes `{payload, traceId, userId}` into the queue.
- The Worker restores MDC context immediately upon receiving the message, allowing cross-system tracking.

**Error Handling:**
- `ack`: Completed successfully (or permanently failed) → RPOP discards from queue.
- `nack`: Retry needed → re-queue by executing RPUSH to tail.

---

## 7. Complete Event Flow Diagram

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

---

## 8. Scheduler Reference Table

| Class | Cron / Period | Action | Activation Condition |
|--------|------------|------|------------|
| `JobCollectionScheduler` | Cron per source (`*/30m`, `*/60m`, `*/6h`) | Polls jobs from external board APIs | Always Active |
| `JobExpiryScheduler` | `0 0 2 * * *` (Daily 02:00) | Expires jobs exceeding missing runs limit | Always Active |
| `MatchCleanupScheduler` | `0 30 3 * * *` (Daily 03:30) | Purges match records for expired jobs | Always Active |
| `DailyDigestScheduler` | `0 0 8 * * *` (Daily 08:00 UTC) | Spawns DailyDigestAgent run | `app.digest.scheduler.enabled=true` |
| `WeeklyReportScheduler` | `0 0 0 * * MON` (Every Monday) | Generates AI advisor reports for all users | Always Active |
| `ResumeAnalysisWorker` | fixedDelay=1000ms | Consumes queue:resume-analysis | Always Active |
| `GithubSyncWorker` | fixedDelay=1000ms | Consumes queue:github-sync | Always Active |
| `JobNormalizationWorker` | fixedDelay=500ms | Consumes queue:job-normalization | Always Active |
| `MatchRecalculationWorker` | fixedDelay=2000ms | Consumes queue:match-recalculation | Always Active |
| `AdvisorReportWorker` | fixedDelay=? | Consumes queue:advisor-report | Always Active |

---

## 9. Deployment Configuration (Docker Compose)

```mermaid
graph TB
    subgraph LOCAL["Local Dev (docker-compose)"]
        PG[PostgreSQL 15<br/>:5432]
        MONGO[MongoDB 7.0<br/>:27017]
        REDIS[Redis 7.2<br/>:6379]
    end

    subgraph APP["Spring Boot App :8080"]
        CAREEROS[CareerOS]
    end

    subgraph EXT["External Services"]
        BEANLLM[beanllm<br/>AI Proxy :8002]
        DINOBOT_SVC[dinobot<br/>Discord Bot :8001]
        OPENAI[OpenAI API]
    end

    CAREEROS --> PG
    CAREEROS --> MONGO
    CAREEROS --> REDIS
    CAREEROS --> BEANLLM
    CAREEROS --> DINOBOT_SVC
    BEANLLM --> OPENAI
```

**Environment Mappings:**

| Item | Local (`application-local.yml`) | Production |
|------|-------------------------------|------|
| AI | `provider: mock` (stub) | `provider: openai` |
| Storage | `type: local` | `type: s3` |
| Security | `security.enabled: false` | `security.enabled: true` |
| Digest Scheduler | `enabled: false` | `enabled: true` (Single Instance) |
| JWT Secret | Temp dummy secret | Env variable `JWT_SECRET` |

**Primary Environment Variables:**

```
JWT_SECRET              — HMAC key (>32 bytes)
AI_PROVIDER             — openai | mock
AI_API_KEY              — OpenAI API Key credentials
BEANLLM_URL             — AI proxy gateway url
DINOBOT_BASE_URL        — Webhook listener bot url
DINOBOT_WEBHOOK_SECRET  — Webhook security verification key
DIGEST_SCHEDULER_ENABLED — true (production instance)
```

> [!WARNING]
> **Production Secrets & Scheduling Constraints**: Production secrets such as `JWT_SECRET` and `AI_API_KEY` must never be stored in plaintext configs or commit history. Inject them dynamically using ECS task definitions integrated with AWS Secrets Manager. In addition, the `DailyDigestScheduler` must be enabled on a single instance only to prevent duplicate webhook notifications.

---

## 10. Observability

| Dimension | Implementation |
|------|------|
| Trace ID | MDC `traceId` context generated per request, passed via `X-Trace-Id` headers. |
| Structured Logging | Logback JSON output format, containing `userId` and `traceId`. |
| PII Masking | `LoggingAspect` scrub policy — automatically filters passwords, emails, and OAuth tokens. |
| Metrics | Micrometer + Prometheus (`careeros.match.calculation.total`, `careeros.ai.call.total`, etc.). |
| Health Check | `/actuator/health` (public) and private endpoints (IP-restricted). |

---

[◀ Previous (Backend Index)](../README.md) | [Next (ERD Specification) ▶](../database/erd.md)

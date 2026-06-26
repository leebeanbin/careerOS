# 🚀 CareerOS

<p align="left">
  <img src="https://img.shields.io/badge/Java-17-007396?style=flat-square&logo=openjdk&logoColor=white" alt="Java 17" />&nbsp;
  <img src="https://img.shields.io/badge/Spring_Boot-3.3-6DB33F?style=flat-square&logo=spring-boot&logoColor=white" alt="Spring Boot 3.3" />&nbsp;
  <img src="https://img.shields.io/badge/PostgreSQL-15-4169E1?style=flat-square&logo=postgresql&logoColor=white" alt="PostgreSQL 15" />&nbsp;
  <img src="https://img.shields.io/badge/MongoDB-7.0-47A248?style=flat-square&logo=mongodb&logoColor=white" alt="MongoDB 7.0" />&nbsp;
  <img src="https://img.shields.io/badge/Redis-7.2-DC382D?style=flat-square&logo=redis&logoColor=white" alt="Redis 7.2" />&nbsp;
  <img src="https://img.shields.io/badge/Python-3.10-3776AB?style=flat-square&logo=python&logoColor=white" alt="Python 3.10" />
</p>

🌐 **English** | [한국어](./README.ko.md)

📖 **[Start Reading the Documentation (Book Format) ➔](./docs/README.md)**

AI Career Advisor for developers. CareerOS analyzes your resume and GitHub, monitors the job market, scores job matches with explainable breakdowns, and surfaces personalized skill gaps and next actions.

---

## Portfolio Ecosystem

CareerOS is the backend hub of a three-project portfolio (beanllm, careerOS, dinobot) built end-to-end by the same author to provide an AI-driven career search experience.

For the system connection diagram, detailed data contracts, and integration specifications, see the [Portfolio Ecosystem Architecture Specification](./docs/architecture/ecosystem.md).

---

## Tech Stack

### 💻 Runtime & Core
* **Language & Framework:** ![Java 17](https://img.shields.io/badge/Java-17-007396?style=flat-square&logo=openjdk&logoColor=white)&nbsp;&nbsp;![Spring Boot 3.3](https://img.shields.io/badge/Spring_Boot-3.3-6DB33F?style=flat-square&logo=spring-boot&logoColor=white) &mdash; Built on Java 17 and Spring Boot 3.3. Leverages [Modular Monolith Architecture](./docs/adr/ADR-006-modular-monolith.md) and [Spring Application Events](./docs/adr/ADR-005-spring-application-event.md) for decoupled domain boundaries (Detailed in [System Overview](./docs/backend/architecture/system-overview.md)).

### 🗄️ Database & Storage
* **Primary Relational DB:** ![PostgreSQL 15](https://img.shields.io/badge/PostgreSQL-15-4169E1?style=flat-square&logo=postgresql&logoColor=white) &mdash; Handles structured user and authentication data, with migrations managed via Flyway. Decided in [ADR-001: Hybrid PostgreSQL/MongoDB Storage](./docs/adr/ADR-001-postgresql-mongodb-hybrid.md) and defined in [Database ERD Specs](./docs/backend/database/erd.md).
* **Document Database:** ![MongoDB 7.0](https://img.shields.io/badge/MongoDB-7.0-47A248?style=flat-square&logo=mongodb&logoColor=white) &mdash; Houses large-scale jobs, candidate profile graphs, match results, and notifications. Modeled in [Database ERD Specs](./docs/backend/database/erd.md).
* **File Storage:** ![Local File System](https://img.shields.io/badge/Local_Storage-grey?style=flat-square) &nbsp;&nbsp;![AWS S3](https://img.shields.io/badge/AWS_S3-FF9900?style=flat-square&logo=amazons3&logoColor=white) &mdash; Uses local storage for development and AWS S3 for production environment uploads (Refer to [AWS ECS Infrastructure Spec](./docs/infra/deployment/aws-ecs.md)).

### ⚡ Cache & Queue
* **In-Memory Store:** ![Redis 7.2](https://img.shields.io/badge/Redis-7.2-DC382D?style=flat-square&logo=redis&logoColor=white) &mdash; Powering [JWT Rotation Whitelist & Logout Blacklist](./docs/adr/ADR-002-jwt-redis-token.md), match result caching (30-min TTL), and [Redis Queue-Worker Asynchronous Processing](./docs/adr/ADR-003-redis-queue-worker.md).

### 🧠 AI Infrastructure
* **LLM Client Gateway:** **[beanllm](https://github.com/leebeanbin/beanllm)** &mdash; Unified custom gateway PyPI library for centralized API key management and model rotation. Built using [AI Provider Abstraction Pattern](./docs/adr/ADR-004-ai-provider-abstraction.md).
* **Core Models:** ![OpenAI](https://img.shields.io/badge/OpenAI-gpt--4o-412991?style=flat-square&logo=openai&logoColor=white)&nbsp;&nbsp;![Anthropic](https://img.shields.io/badge/Anthropic_Claude-D10A34?style=flat-square&logo=anthropic&logoColor=white) &mdash; Model routing policy using GPT-4o for complex analysis and Claude/GPT-4o-mini for fast schema extractions. Integrated with [Deterministic Match Scoring](./docs/adr/ADR-007-deterministic-match-scoring.md).

### 📊 Observability & DevOps
* **Monitoring & Metrics:** ![Prometheus](https://img.shields.io/badge/Prometheus-E6522C?style=flat-square&logo=prometheus&logoColor=white)&nbsp;&nbsp;![Grafana](https://img.shields.io/badge/Grafana-F46800?style=flat-square&logo=grafana&logoColor=white) &mdash; Micrometer integration scraping Prometheus metrics, paired with MDC trace propagation and [Structured JSON Logging Specifications](./docs/infra/monitoring/logging-fields.md) (Dashboard layout detailed in [Grafana Dashboard Specs](./docs/infra/monitoring/grafana.md)).

---

## Architecture

Domain-driven Modular Monolith — 14 domains decoupled via Spring ApplicationEvents.

### 🗺️ System Architecture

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

### 🔄 Async Event Flow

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

### ⚙️ Queue & Worker Architecture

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

### 📁 Code Structure
```
domain/{domain}/controller   — HTTP endpoints & payload mappings
domain/{domain}/service      — Business logic boundaries
domain/{domain}/repository   — Persistence adapters (PostgreSQL/MongoDB)
domain/{domain}/entity       — Database models (@Entity/@Document)
domain/{domain}/dto          — Data transfer objects (Java records)
domain/{domain}/event        — Spring ApplicationEvents
global/{common,exception,security,lock,config,aop,ai,storage}
```

### Domains

| Domain | Responsibility |
|---|---|
| `auth` | JWT signup / login / token reissue / logout |
| `user` | User profile, soft-delete |
| `resume` | PDF upload, text extraction, AI analysis, status lifecycle |
| `candidate` | Candidate Graph (skills + evidence), preferences |
| `github` | OAuth connect, public username mode, repository sync, evidence |
| `job` | Raw job ingestion, AI normalization, search, apply-click, saved |
| `collector` | Greenhouse / Lever / Saramin job collectors |
| `match` | Score calculation (skill + evidence + role + preference + freshness) |
| `advisor` | AI-first advisor report with rule-based fallback, dashboard cache |
| `notification` | In-app career event notifications |
| `taxonomy` | Skill and role taxonomy with alias normalization |
| `audit` | AI call history logging |
| `digest` | Daily job digest pipeline (DailyDigestAgent, 08:00 UTC scheduler) |
| `agent` | ResumeMatchingAgent — similarity search + AI narrative generation |
| `onboarding` | Guided onboarding flow driven by dinobot (CAREER_GOAL → RESUME → GITHUB → COMPLETE) |

### Global Modules

| Module | Responsibility |
|---|---|
| `global/ai/harness` | Harness Engine — multi-step AI workflow orchestration |
| `global/outbound` | NotificationChannelRouter (Discord webhook + Telegram) |

---

## Key Engineering Challenges & Resolution Stories

### 🛠️ 1. Transaction Boundary Race Conditions in Asynchronous Event Chains
* **Context:** The application follows a Modular Monolith architecture where domain boundaries are kept clean by executing decoupled business logic via Spring `ApplicationEvents`. For instance, when a candidate uploads a resume, the `ResumeUploadedEvent` triggers background AI processing.
* **Challenge:** In early runs, the asynchronous background thread would start executing AI parsing immediately. Since the parent HTTP controller thread hadn't committed its database transaction yet, the background thread attempted to query the newly uploaded resume record and encountered a DB read miss (`EntityNotFoundException` / stale read).
* **Resolution:** Replaced `@EventListener` with Spring's `@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)`. This deferred the event consumption until the publishing transaction committed successfully. Combined with Redis distributed locks (`lock:resume-analysis:{userId}:{resumeId}`), this eliminated race conditions and guaranteed data consistency across asynchronous threads.
* **Documented in:** [ADR-005: Spring ApplicationEvents and Threading Model](./docs/adr/ADR-005-spring-application-event.md) and [ADR-006: Modular Monolith System Design](./docs/adr/ADR-006-modular-monolith.md).

### ⚡ 2. Logical Data Integrity in Hybrid Relational-NoSQL Storage
* **Context:** The system utilizes a hybrid database topology: PostgreSQL for transactional security and user accounts, and MongoDB for large-scale job listings, unstructured candidate graphs, and match histories.
* **Challenge:** There are no physical foreign key constraints at the database level between PostgreSQL and MongoDB. If a user deletes their account, relational integrity is threatened, leaving orphaned profiles, files, and match evaluations in MongoDB.
* **Resolution:** Implemented application-level transactional orchestration and asynchronous cleanup events. PostgreSQL operates a soft-delete mechanism, marking users as `DEACTIVATED`. A `UserDeletedEvent` is then broadcast, triggering background worker jobs that clean up associated MongoDB candidate graphs, unsave jobs, and delete S3 resume objects. Distributed locks verify user status dynamically at the API gateway layer to prevent deactivated users from triggering new resource writes.
* **Documented in:** [ADR-001: Hybrid PostgreSQL and MongoDB Storage](./docs/adr/ADR-001-postgresql-mongodb-hybrid.md) and [Database ERD Spec](./docs/backend/database/erd.md).

### 🧠 3. Multi-Step LLM Flow Failures & Token Budget Management
* **Context:** The AI resume-to-job matching flow runs complex, sequential pipelines (e.g., LoadContext → VectorSearch → BatchScore → GenerateNarrative) orchestrated by a custom-built Harness Engine.
* **Challenge:** LLM calls are subject to rate limiting, transit timeouts, or schema structure parsing failures, which would leave processing workflows permanently hung in a `PROCESSING` state. Additionally, sending large candidate profiles and repository READMEs exceeded LLM context window token budgets.
* **Resolution:**
  - Designed an `AgentRetryManager` integrating an exponential backoff policy alongside an automatic rule-based fallback generator (reverts to deterministic matching logic if AI calls fail repeatedly).
  - Integrated `TokenBudgetManager` running a `SmartTruncationStrategy` that slices large input payloads to keep the most relevant content (front 70% + back 30%) and drops temporary variables from memory immediately after step completion (`ContextPruner`).
* **Documented in:** [ADR-004: AI Gateway & Provider Abstraction](./docs/adr/ADR-004-ai-provider-abstraction.md) and [Harness Engine Specification](./docs/backend/architecture/system-overview.md#5-harness-engine).

---

## Harness Engine

`global/ai/harness/` is a multi-step AI workflow orchestration layer that sits above the existing `AiStructuredExtractorImpl`. It provides:

- **AgentPlanner** — maps `AgentIntent` to an ordered `List<AgentStep>` (swappable with LLM-based planner via `app.harness.planner=llm`)
- **AgentWorkflowEngine** — executes steps sequentially, accumulating output in an immutable `AgentContext`
- **AgentRetryManager** — delegates to `AiFallbackPolicy` for retry decisions
- **AgentEvaluator** — wraps `AiJsonParser` for schema validation on every AI output
- **HarnessLogger** — propagates `runId` in MDC, delegates to `AuditService`
- **TokenBudgetManager** — enforces per-step character budgets; `SmartTruncationStrategy` keeps the front 70% + back 30%
- **ContextPruner** — drops raw data keys after a step finishes to prevent memory bloat

All components are interfaces — swap implementations with `@Primary` + `@ConditionalOnProperty`.

### Agents

| Agent | Intent | Steps |
|---|---|---|
| `DailyDigestAgent` | `DAILY_DIGEST` | FetchNewJobs → ScoreForAllUsers → Deduplicate → Format → PostToWebhook |
| `ResumeMatchingAgent` | `RESUME_MATCHING` | LoadContext → FindSimilarJobs → BatchScore → GenerateNarrative |
| `OnboardingAgent` | `ONBOARDING` | ValidateCareerGoal → ProcessResume → AnalyzePinnedRepos → BuildInitialGraph |

### GitHub Repository Selection

`domain/github/strategy/` provides three strategies composed by `HybridRepoSelectionStrategy`:

1. `UserDesignatedStrategy` — repos the user explicitly named during onboarding (highest priority)
2. `PinnedRepoStrategy` — GitHub GraphQL pinned items (up to 6)
3. `HeuristicRepoStrategy` — scored by README presence, push recency, star count, dependency files (up to 9)

Hybrid result is deduplicated and capped at 15 repos.

---

## dinobot Integration

CareerOS pushes job digests and onboarding events to [dinobot](https://github.com/leebeanbin/dinobot), a Discord + FastAPI bot.

### How it works

```
CareerOS DailyDigestAgent
  └── PostToWebhookStep
        └── NotificationChannelRouter
              ├── DiscordWebhookChannel  → POST dinobot /careeros/jobs/daily
              └── TelegramNotificationChannel  → Telegram Bot API (direct)
```

### Required CareerOS config

```yaml
app:
  dinobot:
    base-url: ${DINOBOT_BASE_URL:http://localhost:8001}
    webhook-secret: ${DINOBOT_WEBHOOK_SECRET:}
  telegram:
    enabled: ${TELEGRAM_ENABLED:false}
    bot-token: ${TELEGRAM_BOT_TOKEN:}
    chat-id: ${TELEGRAM_CHAT_ID:}
  digest:
    scheduler:
      enabled: ${DIGEST_SCHEDULER_ENABLED:false}
      cron: ${DIGEST_CRON:0 0 8 * * *}
  harness:
    models:
      generate-narrative: ${AI_MODEL_NARRATIVE:gpt-4o}
      resume-extraction: ${AI_MODEL_EXTRACTION:gpt-4o-mini}
    budget:
      resume-extraction: 8000
      github-readme: 2000
```

See `docs/specs/` for the full spec and [dinobot README](https://github.com/leebeanbin/dinobot) for the receiving side.

---

## Getting Started

### Prerequisites

- Docker & Docker Compose
- Java 17
- AI API key (OpenAI-compatible or Anthropic)

### 1. Start infrastructure

```bash
docker compose up -d
```

This starts MongoDB 7.0, Redis 7.2, and PostgreSQL 15.

### 2. Configure environment

Create `src/main/resources/application-local.yml`:

```yaml
app:
  security:
    enabled: false   # skip JWT in local dev
  ai:
    provider: mock   # or openai / claude
    api-key: ${AI_API_KEY:}
  storage:
    type: local
```

Or set environment variables:

```bash
export AI_PROVIDER=openai
export AI_API_KEY=sk-...
export JWT_SECRET=your-32-byte-secret-here-must-be-long
```

### 3. Run

```bash
./gradlew bootRun --args='--spring.profiles.active=local'
```

### 4. Test

```bash
./gradlew test
```

Tests use Testcontainers (MongoDB + PostgreSQL spun up automatically). No local infrastructure needed for tests.

---

## Security

All `/api/v1/**` endpoints require `Authorization: Bearer <access_token>` (JWT).  
Public exceptions: `/api/v1/auth/**` and `/actuator/health`.  
Admin endpoints additionally require `ADMIN` role embedded in the JWT.

Without a valid token → `401 {"status":"ERROR","code":"E002","message":"인증이 필요합니다."}`.

---

## API References

All API responses conform to a unified wrapper envelope (`ApiResponse<T>`). Endpoint specs, query filters, and response contracts are fully documented by domain:

📖 **[Complete Backend API Reference Index ➔](./docs/backend/README.md)**

* **Auth & User APIs** ([Auth Reference](./docs/backend/api/auth.md)) &mdash; SignUp, Login, JWT access/refresh token rotation, and profile management.
* **Resume & Candidate Graph APIs** ([Resume Reference](./docs/backend/api/resume.md) / [Candidate Reference](./docs/backend/api/candidate.md)) &mdash; PDF OCR extraction, AI skill tagging, and candidate preferences graph.
* **GitHub Sync & Evidence APIs** ([GitHub Reference](./docs/backend/api/github.md)) &mdash; OAuth repository analysis, code volume telemetry, and skill verification logging.
* **Job & Matching Engines** ([Job Reference](./docs/backend/api/job.md) / [Matching Reference](./docs/backend/api/match.md)) &mdash; Atlas Vector search, semantic job search, and match fitness scoring with narrative explanations.
* **Advisor & Notification Services** ([Advisor Reference](./docs/backend/api/advisor.md) / [Notification Reference](./docs/backend/api/notification.md)) &mdash; AI career advisor reports, rule-based fallback generators, and in-app triggers.

---

## AI Configuration

```yaml
app:
  ai:
    provider: openai   # openai | claude | mock
    api-key: ${AI_API_KEY}
    base-url: https://api.openai.com/v1
    model:
      extraction: gpt-4o-mini
      advisor: gpt-4o
```

- `openai` — OpenAI-compatible (also works with Ollama, DeepSeek, Gemini)
- `claude` — Anthropic Messages API
- `mock` — Stub responses, used in all tests

AI calls have retry logic, JSON schema validation, and automatic fallback (rule-based advisor if AI fails).

---

## Match Scoring

Scores are 0–100, calculated deterministically. The breakdown and logic of each component is described below:

![Match Score Breakdown](docs/assets/match-score-breakdown.png)

| Component | Weight | Source |
|---|---|---|
| Skill match | 45 | Resume + GitHub skills vs. required skills |
| Evidence | 25 | GitHub repos confirm claimed skills |
| Role fit | 15 | Primary role category alignment |
| Preferences | 10 | Remote type, country, employment type |
| Freshness | 5 | Job posted within 30 days |

Strong match threshold: score ≥ 70 → triggers `STRONG_MATCH_FOUND` notification.

---

## HTTP Test Files

`/http/` contains `.http` files for every endpoint, usable in IntelliJ HTTP Client or VS Code REST Client.

Configure `http/http-client.env.json` with your `baseUrl` and `accessToken`.

---

## Project Knowledge Base

`/wiki/` contains domain pages, architecture decisions, AI prompts, and implementation conventions — designed as Karpathy-style long-term memory for both developers and AI agents.

- `wiki/index.md` — overview
- `wiki/agent-tasks.md` — task-to-context routing table
- `wiki/backend/ai.md` — AI provider, prompts, fallback rules
- `wiki/backend/matching.md` — score formula and weights
- `wiki/backend/advisor.md` — report generation logic

---

## License

Private — all rights reserved.

---

📖 **[Start Reading the Documentation (Book Format) ➔](./docs/README.md)**

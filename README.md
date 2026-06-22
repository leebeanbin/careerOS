# CareerOS

AI Career Advisor for developers. CareerOS analyzes your resume and GitHub, monitors the job market, scores job matches with explainable breakdowns, and surfaces personalized skill gaps and next actions.

---

## Tech Stack

| Layer | Technology |
|---|---|
| Runtime | Java 17, Spring Boot 3.3 |
| Primary DB | PostgreSQL 15 (user/auth via JPA + Flyway) |
| Document DB | MongoDB 7.0 (jobs, matches, graphs, notifications) |
| Cache / Queue | Redis 7.2 (JWT rotation, match cache, async queues) |
| AI | OpenAI-compatible API (GPT-4o / GPT-4o-mini) or Anthropic Claude |
| File storage | Local (dev) / AWS S3 (production) |
| Observability | Micrometer + Prometheus, MDC trace IDs, structured JSON logging |

---

## Architecture

Domain-driven, following the [openFinance](https://github.com/leebeanbin/openFinance) project structure.

```
domain/{domain}/controller
domain/{domain}/service
domain/{domain}/repository
domain/{domain}/entity
domain/{domain}/dto
domain/{domain}/event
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

## API Overview

All responses use `ApiResponse<T>`:

```json
{ "status": "SUCCESS", "message": "...", "data": { ... } }
```

Errors return `{ "status": "ERROR", "code": "Xnnn", "message": "..." }`.

### Auth

| Method | Path | Description |
|---|---|---|
| POST | `/api/v1/auth/signup` | Register |
| POST | `/api/v1/auth/login` | Login → access + refresh token |
| POST | `/api/v1/auth/reissue` | Rotate tokens |
| POST | `/api/v1/auth/logout` | Revoke tokens |

### User

| Method | Path | Description |
|---|---|---|
| GET | `/api/v1/users/me` | My profile |
| PATCH | `/api/v1/users/me` | Update profile |
| DELETE | `/api/v1/users/me` | Deactivate account |

### Resume

| Method | Path | Description |
|---|---|---|
| POST | `/api/v1/resumes` | Upload PDF |
| GET | `/api/v1/resumes` | List resumes |
| GET | `/api/v1/resumes/{id}` | Resume detail |
| GET | `/api/v1/resumes/{id}/analysis` | Analysis result |
| PATCH | `/api/v1/resumes/{id}/active` | Set active resume |
| DELETE | `/api/v1/resumes/{id}` | Delete resume |

### Candidate

| Method | Path | Description |
|---|---|---|
| GET | `/api/v1/candidates/me/graph` | Candidate graph (skills + evidence) |
| PATCH | `/api/v1/candidates/me/preferences` | Update job preferences |

### GitHub

| Method | Path | Description |
|---|---|---|
| POST | `/api/v1/github/connect` | Connect (OAuth or public username) |
| DELETE | `/api/v1/github` | Disconnect |
| POST | `/api/v1/github/sync` | Trigger repository sync |
| GET | `/api/v1/github/sync/{syncId}` | Poll sync status |
| GET | `/api/v1/github/repositories` | List analyzed repositories |
| PATCH | `/api/v1/github/repositories/{id}` | Include / exclude repository |

### Jobs

| Method | Path | Description |
|---|---|---|
| GET | `/api/v1/jobs` | Search (keyword, country, role, type, remote, skill) — cursor paginated |
| GET | `/api/v1/jobs/{id}` | Job detail |
| POST | `/api/v1/jobs/{id}/apply-click` | Record apply click → return apply URL |
| POST | `/api/v1/jobs/{id}/save` | Save job |
| DELETE | `/api/v1/jobs/{id}/save` | Unsave job |
| GET | `/api/v1/jobs/saved` | Saved job list |

### Matching

| Method | Path | Description |
|---|---|---|
| GET | `/api/v1/matches` | Top matches (Redis-cached, 30 min TTL) |
| GET | `/api/v1/matches/{id}` | Match detail with score breakdown and explanation |

### Advisor

| Method | Path | Description |
|---|---|---|
| POST | `/api/v1/advisor/report` | Trigger AI advisor report (async) |
| GET | `/api/v1/advisor/dashboard` | Latest dashboard (Redis-cached) |
| GET | `/api/v1/advisor/reports` | Report history (paginated) |
| GET | `/api/v1/advisor/reports/{id}` | Report detail |

### Notifications

| Method | Path | Description |
|---|---|---|
| GET | `/api/v1/notifications` | List notifications (cursor paginated) |
| PATCH | `/api/v1/notifications/{id}/read` | Mark read |

### Taxonomy

| Method | Path | Description |
|---|---|---|
| GET | `/api/v1/taxonomy/skills` | All skill taxonomy entries |
| GET | `/api/v1/taxonomy/roles` | All role taxonomy entries |

### Admin (localhost only)

| Method | Path | Description |
|---|---|---|
| GET | `/internal/api/v1/health` | Health check |
| POST | `/internal/api/v1/collectors/jobs/run` | Trigger job collection run |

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

Scores are 0–100, calculated deterministically:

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

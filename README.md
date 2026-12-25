# 🚀 CareerOS

[![CareerOS CI](https://github.com/leebeanbin/careerOS/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/leebeanbin/careerOS/actions/workflows/ci.yml)

<p align="left">
  <img src="https://img.shields.io/badge/Java-17-007396?style=flat-square&logo=openjdk&logoColor=white" alt="Java 17" />&nbsp;
  <img src="https://img.shields.io/badge/Spring_Boot-3.3-6DB33F?style=flat-square&logo=spring-boot&logoColor=white" alt="Spring Boot 3.3" />&nbsp;
  <img src="https://img.shields.io/badge/PostgreSQL-15-4169E1?style=flat-square&logo=postgresql&logoColor=white" alt="PostgreSQL 15" />&nbsp;
  <img src="https://img.shields.io/badge/MongoDB-7.0-47A248?style=flat-square&logo=mongodb&logoColor=white" alt="MongoDB 7.0" />&nbsp;
  <img src="https://img.shields.io/badge/Redis-7.2-DC382D?style=flat-square&logo=redis&logoColor=white" alt="Redis 7.2" />
</p>

🌐 **English** | [한국어](./README.ko.md)

AI Career Advisor for developers. CareerOS analyzes resume and GitHub, scores candidate-to-job fit with explainable breakdowns, and surfaces personalized skill gaps — all HTTP responses under 200ms via async event pipelines.

---

## Portfolio Ecosystem

Three projects built end-to-end by the same author. CareerOS is the backend hub.

| Project | Role | Stack |
|---------|------|-------|
| **[beanllm](https://github.com/leebeanbin/beanllm)** | AI infrastructure — 8 LLM providers, PyPI library | Python · [6,454 passed in CI](https://github.com/leebeanbin/beanllm/actions/runs/51633314760/job/159597736436) |
| **[careerOS](https://github.com/leebeanbin/careerOS)** ← | Career AI platform backend | Spring Boot 3.3 · 543 `@Test` methods · [536 passed in CI](https://github.com/leebeanbin/careerOS/actions/runs/51710601007) |
| **[dinobot](https://github.com/leebeanbin/dinobot)** | Discord career bot + Notion automation | Python · FastAPI · Discord.py |

All AI calls route through beanllm. dinobot delivers daily job digests via CareerOS webhook.

---

## Tech Stack

| Layer | Technology |
|-------|-----------|
| Runtime | Java 17 · Spring Boot 3.3 |
| Primary DB | PostgreSQL 15 (user / auth) |
| Document DB | MongoDB 7.0 (22 collections: jobs, candidates, matches, advisor reports …) |
| Cache / Queue / Lock | Redis 7.2 |
| AI Gateway | [beanllm](https://github.com/leebeanbin/beanllm) — gpt-4o, gpt-4o-mini, text-embedding-3-small |
| File Storage | Local → AWS S3 |
| Observability | Prometheus · Grafana · MDC trace propagation |

---

## Architecture

**Modular Monolith** — 14 domain packages communicate exclusively via Spring `ApplicationEvent`. All expensive work (AI analysis, GitHub sync, match scoring, advisor reports) runs in `@Scheduled` Redis queue workers, keeping HTTP response times under 200ms regardless of AI call latency.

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

→ Event flow, queue/worker details, full class diagrams: [docs/backend/architecture/system-overview.md](./docs/backend/architecture/system-overview.md)

---

## Key Engineering Decisions

**1. Transaction boundary race conditions** — Early async threads attempted DB reads before the parent transaction committed, causing `EntityNotFoundException`. Fixed with `@TransactionalEventListener(AFTER_COMMIT)` + Redis distributed locks (`lock:resume-analysis:{userId}:{resumeId}`). → [ADR-005](./docs/adr/ADR-005-spring-application-event.md)

**2. Cross-database integrity (PostgreSQL + MongoDB)** — No physical FK constraints between databases. Solved with soft-delete (`DEACTIVATED` status) + `UserDeletedEvent` that triggers background workers to clean orphaned MongoDB graphs, S3 objects, and saved jobs. → [ADR-001](./docs/adr/ADR-001-postgresql-mongodb-hybrid.md)

**3. Multi-step AI workflow failures** — LLM calls can rate-limit, timeout, or fail schema validation mid-pipeline. `AgentRetryManager` + exponential backoff handles transient failures; rule-based fallback covers permanent AI unavailability. `TokenBudgetManager` + `SmartTruncationStrategy` (front 70% + back 30%) keeps large payloads within model context windows. → [ADR-004](./docs/adr/ADR-004-ai-provider-abstraction.md)

All 7 architectural decisions: [docs/adr/](./docs/adr/)

---

## Match Scoring

Scores are 0–100, calculated deterministically. Score ≥ 70 → `STRONG_MATCH_FOUND` notification.

![Match Score Breakdown](docs/assets/match-score-breakdown.png)

| Component | Weight | Source |
|---|---|---|
| Skill match | 45 | Resume + GitHub skills vs. required skills |
| Evidence | 25 | GitHub repos confirm claimed skills |
| Role fit | 15 | Primary role category alignment |
| Preferences | 10 | Remote type, country, employment type |
| Freshness | 5 | Job posted within 30 days |

---

## Getting Started

Run Gradle with JDK 17. If another JDK is your default, set `JAVA_HOME` to your JDK 17 installation.

```bash
# 1. Start infrastructure (MongoDB, Redis, PostgreSQL)
docker compose up -d

# 2. Configure
export AI_API_KEY=sk-...
export JWT_SECRET=<32-char-minimum-secret>

# 3. Run
./gradlew bootRun --args='--spring.profiles.active=local'

# 4. Test (Testcontainers — no local infra needed)
./gradlew test
```

Full setup guide: [docs/QUICK_START.md](./docs/QUICK_START.md) · HTTP test files: [http/](./http/)

---

## Documentation

| | |
|--|--|
| [System Overview](docs/backend/architecture/system-overview.md) | Architecture diagrams, event flow, queue workers, Harness Engine |
| [API Reference](docs/backend/README.md) | 10 domain REST APIs |
| [Domain Wiki](wiki/backend/README.md) | Domain rules, event flows, concurrency notes |
| [ADRs](docs/adr/) | 7 architecture decisions |
| [Security Config](docs/backend/security/security-config.md) | JWT, AES-256-GCM, CORS, IP allowlist |
| [Wiki Index](wiki/index.md) | Project knowledge base |

---

License: Private — all rights reserved.

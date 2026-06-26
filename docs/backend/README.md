# Backend Documentation Index

🌐 **English** | [한국어](./README.ko.md)

This directory contains specifications, diagrams, and decisions relating directly to the Spring Boot backend application.

---

## 🗺️ Architecture Specs

* [System Overview](architecture/system-overview.md) — Domain packages layout, layered port-adapter pattern, and full class diagrams.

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

**Async Event Flow** — Full event chain: `ResumeUploadedEvent` → Analysis → Candidate Graph → Matching → Advisor Report.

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

**Queue & Worker Architecture** — Redis LPUSH/RPOP worker pipeline with MDC context propagation.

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

**Match Score Breakdown** — Weights and formulas for candidate-to-job fitness calculation.

![Match Score Breakdown](../assets/match-score-breakdown.png)

---

## 🔗 Complete API References

Concise endpoint references by domain. Full flow documentation lives in [wiki/backend/](../../wiki/backend/).

* [Auth & User API](api/auth.md) — Signup, login, JWT token rotation (Access/Refresh), and user profile management.
* [Resume API](api/resume.md) — PDF upload, OCR text parsing, and AI-driven skill extraction.
* [Candidate API](api/candidate.md) — Candidate Graph retrieval and country/role/remote job preferences.
* [GitHub API](api/github.md) — OAuth & public ID sync, repository heuristic analysis, and skill evidence logging.
* [Job API](api/job.md) — Job search (keyword + semantic), saved jobs, apply-click logs, and admin CRUD.
* [Matching API](api/match.md) — Match score calculation and AI narrative explanations.
* [Advisor API](api/advisor.md) — AI advisor report generation and dashboard cache retrieval.
* [Notification API](api/notification.md) — In-app notification lists and read/unread lifecycle.
* [Taxonomy API](api/taxonomy.md) — Core skill and role dictionaries with alias mappings.
* [Audit API](api/audit.md) — AI token usage budgets and API request metrics logs.

---

## 💾 Database & Security

* [ERD Specification](database/erd.md) — Entity definitions, MongoDB models, index optimizations, and relational mappings.
* ![ERD Diagram](../assets/erd-visual.png)
* [Security Configuration](security/security-config.md) — IP allowlists, CORS setups, JWT filter, and AES-256 token encryption.

---

[◀ Previous (Security Configuration)](security/security-config.md) | [Main Index](../README.md) | [Next (Auth API Reference) ▶](api/auth.md)

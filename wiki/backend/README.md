# Backend Domain Overview

CareerOS 백엔드 도메인 문서 진입점.

---

## 시스템 아키텍처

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

## ERD

![ERD](../../docs/assets/erd-visual.png)

---

## 도메인 목록

| 도메인 | 설명 | 문서 |
|--------|------|------|
| Auth | 회원가입·로그인·토큰 갱신 | [auth.md](auth.md) |
| Resume | PDF 업로드·OCR·AI 분석 | [resume.md](resume.md) |
| Candidate | CandidateGraph, 스킬/경력 증거 모델 | [candidate.md](candidate.md) |
| GitHub | OAuth/사용자명 연동·레포 분석 | [github.md](github.md) |
| Job | 공고 정규화·검색·저장 | [job.md](job.md) |
| Collector | 외부 채용 소스 수집 파이프라인 | [collector.md](collector.md) |
| Sources | 수집 소스 정책·API 계약 | [sources.md](sources.md) |
| Matching | 적합도 점수 계산·설명 생성 | [matching.md](matching.md) |
| Advisor | AI 어드바이저 리포트·대시보드 | [advisor.md](advisor.md) |
| Taxonomy | 스킬·역할 표준 분류 데이터 | [taxonomy.md](taxonomy.md) |
| Notification | 인앱 알림 저장·조회 | [notification.md](notification.md) |
| Digest | 일별 채용 다이제스트 발송 | [digest.md](digest.md) |
| Audit | 도메인 이벤트 감사 로그 | [audit.md](audit.md) |
| AI | AI 프로바이더·프롬프트·폴백 규칙 | [ai.md](ai.md) |
| Harness | 멀티스텝 AI 워크플로우 엔진 | [harness.md](harness.md) |

---

## 이벤트 흐름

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

## 큐 / Worker 아키텍처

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

## 데이터 흐름 요약

```
Resume PDF → ResumeAnalysisWorker → CandidateGraph

GitHub → GithubSyncWorker → GithubRepositoryAnalysis → CandidateGraph

JobCollectionScheduler → Collectors → RawJob
  → JobNormalizationWorker → Job
  → MatchRecalculationWorker → Match → Advisor

DailyDigestScheduler (08:00 KST) → HarnessEngine → Discord/Telegram
```

## 영속성 분리

| 도메인 | 저장소 |
|--------|--------|
| User / Auth | PostgreSQL |
| Resume, Candidate, GitHub, Job, Match, Advisor, Audit, Notification | MongoDB |
| Cache / Queue / Lock | Redis |

전체 아키텍처 규칙은 [wiki/architecture.md](../architecture.md) 참조.

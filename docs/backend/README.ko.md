# 백엔드 기술 명세서 인덱스

🌐 [English](./README.md) | **한국어**

이 디렉토리는 Spring Boot 백엔드 애플리케이션의 세부 아키텍처 설계 사양서, API 계약서, DB 구조도 및 보안 구성 정책 문서를 담고 있습니다.

---

## 🗺️ 아키텍처 상세 설계 사양서

* [아키텍처 개요 (System Overview)](architecture/system-overview.ko.md) — 도메인 레이아웃 구성, 포트-어댑터 레이어 규칙 및 전체 클래스 명세.

```mermaid
graph TB
    subgraph Client["클라이언트"]
        WEB[Web Frontend<br/>:5173]
        DINOBOT[dinobot<br/>Discord Bot<br/>:8001]
    end

    subgraph CareerOS["CareerOS :8080"]
        direction TB
        subgraph API["REST API 레이어"]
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
            AOP[LoggingAspect<br/>PII 마스킹]
            AI_HARNESS[AI Harness Engine]
            OUTBOUND[NotificationChannelRouter]
        end

        subgraph WORKERS["비동기 워커 (@Scheduled)"]
            W1[ResumeAnalysisWorker]
            W2[GithubSyncWorker]
            W3[JobNormalizationWorker]
            W4[MatchRecalculationWorker]
            W5[AdvisorReportWorker]
        end
    end

    subgraph INFRA["인프라"]
        PG[(PostgreSQL 15<br/>users)]
        MONGO[(MongoDB 7.0<br/>22 Collections)]
        REDIS[(Redis 7.2<br/>Cache / Queue / Lock)]
        S3[(AWS S3<br/>이력서 PDF)]
        BEANLLM[beanllm<br/>AI Proxy :8002]
    end

    WEB -- "HTTPS / REST" --> CareerOS
    DINOBOT -- "Webhook POST" --> CareerOS
    CareerOS -- "POST /ai/complete" --> BEANLLM
    BEANLLM --> OPENAI[(OpenAI)]
    CareerOS --> PG
    CareerOS --> MONGO
    CareerOS --> REDIS
    CareerOS --> S3
```

**비동기 이벤트 흐름 (Async Event Flow)** — 전체 이벤트 체인: `ResumeUploadedEvent` → 이력서 분석 → 프로필 그래프 빌드 → 매칭 점수 환산 → 어드바이저 보고서 생성.

```mermaid
flowchart TD
    RESUME_UP[이력서 업로드] -->|ResumeUploadedEvent| ANALYSIS_Q[분석 큐]
    ANALYSIS_Q --> RESUME_AI[AI 분석]
    RESUME_AI -->|ResumeAnalyzedEvent| REBUILD1[CandidateGraph 재빌드]

    GITHUB_SYNC[GitHub 동기화] -->|GithubSyncedEvent| REBUILD2[CandidateGraph 재빌드]

    REBUILD1 -->|CandidateGraphUpdatedEvent| MATCH_STALE[매칭 STALE 표시]
    REBUILD2 -->|CandidateGraphUpdatedEvent| MATCH_STALE
    MATCH_STALE --> MATCH_Q[재계산 큐]

    MATCH_Q --> CALC[점수 계산]
    CALC -->|AdvisorReportRequestedEvent| ADVISOR_Q[어드바이저 큐]
    ADVISOR_Q --> ADVISOR_AI[AI 어드바이저 보고서]
```

**큐 / Worker 아키텍처 (Queue & Worker)** — Redis LPUSH/RPOP 작업 처리 큐 및 MDC 로깅 컨텍스트 전파 구조.

```mermaid
graph LR
    subgraph "이벤트 리스너 (AFTER_COMMIT)"
        EL1[ResumeEventListener] -->|LPUSH| Q1[queue:resume-analysis]
        EL2[GithubEventListener] -->|LPUSH| Q2[queue:github-sync]
        EL3[JobEventListener] -->|LPUSH| Q3[queue:job-normalization]
        EL4[MatchEventListener] -->|LPUSH| Q4[queue:match-recalculation]
        EL5[AdvisorEventListener] -->|LPUSH| Q5[queue:advisor-report]
    end

    subgraph "워커 (@Scheduled fixedDelay)"
        Q1 -->|RPOP| W1[ResumeAnalysisWorker]
        Q2 -->|RPOP| W2[GithubSyncWorker]
        Q3 -->|RPOP| W3[JobNormalizationWorker]
        Q4 -->|RPOP| W4[MatchRecalculationWorker]
        Q5 -->|RPOP| W5[AdvisorReportWorker]
    end
```

**매칭 공식 구조 (Match Score)** — 후보자와 채용 공고 간 적합도 환산 가중치와 세부 스코어 연산 정책.

![Match Score Breakdown](../assets/match-score-breakdown.png)

---

## 🔗 전체 API 명세서 목록

각 도메인별 핵심 REST API 호출 규약입니다. 상세 비즈니스 통합 시나리오는 [wiki/backend/](../../wiki/backend/)를 참조하십시오.

* [인증 및 사용자 API (Auth & User)](api/auth.ko.md) — 회원가입, 로그인, JWT 토큰 로테이션(Access/Refresh), 프로필 수정 및 관리자 제어.
* [이력서 API (Resume)](api/resume.ko.md) — PDF 업로드, OCR 파싱 스캔 및 AI 기반 스킬/이력 구조화 추출.
* [후보자 그래프 API (Candidate)](api/candidate.ko.md) — 개발자 그래프 스킬 맵 및 직군/지역/원격 등 취업 선호도 관리.
* [GitHub 연동 API (GitHub)](api/github.ko.md) — OAuth/퍼블릭 연동, 레포지토리 우선순위 스코어 분석 및 스킬 기여 증거 수집.
* [채용 공고 API (Job)](api/job.ko.md) — 표준화 검색(키워드, 필터, 벡터 임베딩 유사 서치), 공고 저장 및 관리자 CRUD.
* [적합도 매칭 API (Matching)](api/match.ko.md) — 매칭 스코어 상세 정보 조회 및 설명 가능한 맞춤형 AI 내러티브 생성.
* [어드바이저 API (Advisor)](api/advisor.ko.md) — AI 종합 커리어 진단 보고서 생성 및 캐싱 대시보드 조회.
* [알림 API (Notification)](api/notification.ko.md) — 시스템/이벤트 인앱 알림 조회 및 읽음 여부 상태 전환.
* [분류 체계 API (Taxonomy)](api/taxonomy.ko.md) — 마켓 스킬 사전 및 표준 역할 분류 매핑 사전.
* [감사 로그 API (Audit)](api/audit.ko.md) — AI 서비스 호출 비용(사용 토큰 예산) 제어 및 호출 메트릭 모니터링 로그.

---

## 💾 데이터베이스 및 보안 정책

* [ERD 명세서 (ERD Spec)](database/erd.ko.md) — PostgreSQL/MongoDB 영속성 분리 규칙, 컬렉션 모델 관계, 인덱스 성능 최적화.
* ![ERD Diagram](../assets/erd-visual.png)
* [보안 구성 (Security Configuration)](security/security-config.ko.md) — IP 접근 통제(Allowlist), CORS 구성, JWT 인증 필터 및 AES-256 민감 데이터 암호화.

---

[◀ 이전 (보안 정책)](security/security-config.ko.md) | [메인 인덱스](../README.ko.md) | [다음 (인증 API 레퍼런스) ▶](api/auth.ko.md)

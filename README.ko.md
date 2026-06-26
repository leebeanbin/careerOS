# 🚀 CareerOS

<p align="left">
  <img src="https://img.shields.io/badge/Java-17-007396?style=flat-square&logo=openjdk&logoColor=white" alt="Java 17" />&nbsp;
  <img src="https://img.shields.io/badge/Spring_Boot-3.3-6DB33F?style=flat-square&logo=spring-boot&logoColor=white" alt="Spring Boot 3.3" />&nbsp;
  <img src="https://img.shields.io/badge/PostgreSQL-15-4169E1?style=flat-square&logo=postgresql&logoColor=white" alt="PostgreSQL 15" />&nbsp;
  <img src="https://img.shields.io/badge/MongoDB-7.0-47A248?style=flat-square&logo=mongodb&logoColor=white" alt="MongoDB 7.0" />&nbsp;
  <img src="https://img.shields.io/badge/Redis-7.2-DC382D?style=flat-square&logo=redis&logoColor=white" alt="Redis 7.2" />&nbsp;
  <img src="https://img.shields.io/badge/Python-3.10-3776AB?style=flat-square&logo=python&logoColor=white" alt="Python 3.10" />
</p>

🌐 [English](./README.md) | **한국어**

📖 **[문서 순차적으로 읽기 시작하기 (책 형식) ➔](./docs/README.ko.md)**

개발자를 위한 AI 커리어 어드바이저. CareerOS는 이력서와 GitHub을 분석하고, 채용 시장을 모니터링하며, 상세하고 설명 가능한 점수로 공고 적합도를 매기고, 개인화된 스킬 갭 및 다음 행동 지침을 제시합니다.

---

## 포트폴리오 에코시스템 (Portfolio Ecosystem)

CareerOS는 동일한 개발자가 처음부터 끝까지 구축한 3개 프로젝트 포트폴리오(beanllm, careerOS, dinobot)의 백엔드 허브로, AI 기반의 커리어 탐색 여정을 제공합니다.

시스템 연결 다이어그램, 상세 데이터 규격 및 연동 인터페이스 명세는 [포트폴리오 에코시스템 아키텍처 상세 문서](./docs/architecture/ecosystem.ko.md)를 참고하십시오.

---

## 기술 스택 (Tech Stack)

### 💻 런타임 및 코어 (Runtime & Core)
* **언어 및 프레임워크:** ![Java 17](https://img.shields.io/badge/Java-17-007396?style=flat-square&logo=openjdk&logoColor=white)&nbsp;&nbsp;![Spring Boot 3.3](https://img.shields.io/badge/Spring_Boot-3.3-6DB33F?style=flat-square&logo=spring-boot&logoColor=white) &mdash; Java 17 및 Spring Boot 3.3 기반으로 구축되었습니다. 도메인 간 결합도를 낮추기 위해 [모듈러 모놀리스 아키텍처](./docs/adr/ADR-006-modular-monolith.ko.md)와 [Spring Application Event](./docs/adr/ADR-005-spring-application-event.ko.md) 패턴을 도입했습니다 (상세 내용은 [백엔드 시스템 개요](./docs/backend/architecture/system-overview.ko.md) 참고).

### 🗄️ 데이터베이스 및 저장소 (Database & Storage)
* **관계형 데이터베이스:** ![PostgreSQL 15](https://img.shields.io/badge/PostgreSQL-15-4169E1?style=flat-square&logo=postgresql&logoColor=white) &mdash; 사용자 계정 정보 및 보안/권한 데이터를 담당하며, Flyway를 통해 마이그레이션을 관리합니다. [ADR-001: PostgreSQL/MongoDB 하이브리드 저장소](./docs/adr/ADR-001-postgresql-mongodb-hybrid.ko.md) 의사결정을 거쳐 도입되었으며, 스키마 설계는 [데이터베이스 ERD 명세서](./docs/backend/database/erd.ko.md)에 정의되어 있습니다.
* **도큐먼트 데이터베이스:** ![MongoDB 7.0](https://img.shields.io/badge/MongoDB-7.0-47A248?style=flat-square&logo=mongodb&logoColor=white) &mdash; 채용 공고 대용량 데이터, 후보자 스킬 지식 그래프, 매칭 데이터 및 알림 내역을 영속화합니다. 스키마 설계는 [데이터베이스 ERD 명세서](./docs/backend/database/erd.ko.md)에 정의되어 있습니다.
* **파일 저장소:** ![Local File System](https://img.shields.io/badge/Local_Storage-grey?style=flat-square) &nbsp;&nbsp;![AWS S3](https://img.shields.io/badge/AWS_S3-FF9900?style=flat-square&logo=amazons3&logoColor=white) &mdash; 개발 환경에서는 로컬 디스크 스토리지를 사용하며, 프로덕션 환경에서는 AWS S3에 이력서 파일을 업로드합니다 (인프라 구성은 [AWS ECS 배포 명세서](./docs/infra/deployment/aws-ecs.ko.md) 참고).

### ⚡ 캐시 및 메시지 큐 (Cache & Queue)
* **인메모리 저장소:** ![Redis 7.2](https://img.shields.io/badge/Redis-7.2-DC382D?style=flat-square&logo=redis&logoColor=white) &mdash; [Redis 기반 JWT 토큰 재발급 및 로그아웃 블랙리스트 처리](./docs/adr/ADR-002-jwt-redis-token.ko.md), 매칭 연산 결과 캐싱(30분 TTL), [Redis 작업 큐를 활용한 비동기 백그라운드 처리](./docs/adr/ADR-003-redis-queue-worker.ko.md)에 활용됩니다.

### 🧠 AI 인프라 (AI Infrastructure)
* **LLM 클라이언트 게이트웨이:** **[beanllm](https://github.com/leebeanbin/beanllm)** &mdash; API 키 중앙 집중 관리 및 모델 로테이션을 처리하기 위해 자체 배포한 PyPI 통합 라이브러리입니다. [ADR-004: AI 서비스 추상화](./docs/adr/ADR-004-ai-provider-abstraction.ko.md) 설계 규칙을 준수합니다.
* **핵심 AI 모델:** ![OpenAI](https://img.shields.io/badge/OpenAI-gpt--4o-412991?style=flat-square&logo=openai&logoColor=white)&nbsp;&nbsp;![Anthropic](https://img.shields.io/badge/Anthropic_Claude-D10A34?style=flat-square&logo=anthropic&logoColor=white) &mdash; 정교한 분석에는 GPT-4o를, 신속한 스키마 추출에는 GPT-4o-mini 및 Claude를 사용해 동적으로 라우팅합니다. 매칭 알고리즘은 [결정론적 매칭 적합도 연산 스펙](./docs/adr/ADR-007-deterministic-match-scoring.ko.md)을 준수합니다.

### 📊 관찰 가능성 및 인프라 모니터링 (Observability)
* **모니터링:** ![Prometheus](https://img.shields.io/badge/Prometheus-E6522C?style=flat-square&logo=prometheus&logoColor=white)&nbsp;&nbsp;![Grafana](https://img.shields.io/badge/Grafana-F46800?style=flat-square&logo=grafana&logoColor=white) &mdash; Micrometer 연동으로 프로메테우스 메트릭을 수집하고 그라파나 대시보드를 구성했으며, MDC trace ID 전파 및 [정형 JSON 로깅 규격](./docs/infra/monitoring/logging-fields.ko.md)을 준수합니다 (대시보드 세부 연동은 [Grafana 모니터링 명세서](./docs/infra/monitoring/grafana.ko.md) 참고).

---

## 아키텍처 (Architecture)

도메인 주도 설계(DDD) 기반 모듈러 모놀리스 — 14개 도메인이 Spring ApplicationEvent로 분리됩니다.

### 🗺️ 시스템 아키텍처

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
            AI_HARNESS[AI Harness Engine<br/>AgentPlanner/WorkflowEngine]
            OUTBOUND[NotificationChannelRouter<br/>Discord / Telegram]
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
    CareerOS -- "POST /ai/complete<br/>POST /ai/embed" --> BEANLLM
    BEANLLM -- "OpenAI API" --> OPENAI[(OpenAI)]
    CareerOS --> PG
    CareerOS --> MONGO
    CareerOS --> REDIS
    CareerOS --> S3
    CareerOS -- "POST /careeros/jobs/daily" --> DINOBOT
```

### 🔄 비동기 이벤트 흐름

```mermaid
flowchart TD
    SIGNUP[회원가입] -->|UserCreatedEvent| CG_INIT[CandidateGraph 초기화]

    RESUME_UP[이력서 업로드] -->|ResumeUploadedEvent| ANALYSIS_Q[분석 큐]
    ANALYSIS_Q --> RESUME_AI[AI 분석]
    RESUME_AI -->|ResumeAnalyzedEvent| REBUILD1[CandidateGraph 재빌드]

    GITHUB_CON[GitHub 연동] -->|GithubConnectedEvent| SYNC_Q[동기화 큐]
    GITHUB_SYNC[GitHub 동기화] -->|GithubSyncedEvent| REBUILD2[CandidateGraph 재빌드]

    REBUILD1 -->|CandidateGraphUpdatedEvent| MATCH_STALE[매칭 STALE 표시]
    REBUILD2 -->|CandidateGraphUpdatedEvent| MATCH_STALE
    MATCH_STALE --> MATCH_Q[재계산 큐]

    JOB_COLLECT[공고 수집] -->|RawJobCollectedEvent| NORM_Q[정규화 큐]
    NORM_Q --> JOB_AI[AI 정규화 + 임베딩]
    JOB_AI -->|JobNormalizedEvent| MATCH_STALE2[관련 매칭 STALE 표시]
    MATCH_STALE2 --> MATCH_Q

    MATCH_Q --> CALC[점수 계산<br/>MatchCalculator]
    CALC -->|MatchCalculatedEvent| CACHE_EVICT[매칭 캐시 삭제]
    CALC -->|StrongMatchFoundEvent| NOTIF[인앱 알림 생성]
    CALC -->|AdvisorReportRequestedEvent| ADVISOR_Q[어드바이저 큐]

    ADVISOR_Q --> ADVISOR_AI[AI 어드바이저 보고서<br/>+ 규칙 기반 폴백]
    ADVISOR_AI -->|AdvisorReportGeneratedEvent| ADVISOR_CACHE[어드바이저 캐시 갱신]
    ADVISOR_AI -->|AdvisorReportGeneratedEvent| NOTIF2[주간 보고서 알림]
```

### ⚙️ 큐 & 워커 아키텍처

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
        Q1 -->|RPOP| W1[ResumeAnalysisWorker<br/>1000ms]
        Q2 -->|RPOP| W2[GithubSyncWorker<br/>1000ms]
        Q3 -->|RPOP| W3[JobNormalizationWorker<br/>500ms]
        Q4 -->|RPOP| W4[MatchRecalculationWorker<br/>2000ms]
        Q5 -->|RPOP| W5[AdvisorReportWorker]
    end
```

### 📁 코드 패키지 구조
```
domain/{domain}/controller   — HTTP 엔드포인트 및 요청/응답 DTO 매핑
domain/{domain}/service      — 비즈니스 로직 경계 인터페이스 및 구현체
domain/{domain}/repository   — 영속성 어댑터 포트 및 구현체 (PostgreSQL/MongoDB)
domain/{domain}/entity       — 데이터베이스 엔티티 객체 (@Entity/@Document)
domain/{domain}/dto          — 데이터 전송 객체 (Java record 사용)
domain/{domain}/event        — Spring ApplicationEvent (도메인 간 비결합)
global/{common,exception,security,lock,config,aop,ai,storage}
```

### 도메인 목록

| 도메인 | 역할 책임 |
|---|---|
| `auth` | JWT 기반 회원가입 / 로그인 / 토큰 재발행 / 로그아웃 |
| `user` | 사용자 프로필 조회/수정 및 회원 탈퇴(Soft Delete) |
| `resume` | 이력서 PDF 업로드, 텍스트 추출, AI 스킬 추출 분석, 상태 관리 라이프사이클 |
| `candidate` | 개발자 프로필 그래프(스킬 + 증거 기반), 직군/지역 선호도 관리 |
| `github` | OAuth 또는 퍼블릭 ID 기반 연동, 레포지토리 동기화 및 기여 스킬 분석 |
| `job` | 채용 공고 수집, AI 표준 정규화, 스택/의미론적 검색, 북마크, 클릭 집계 |
| `collector` | Greenhouse, Lever, 사람인 등 채용 정보 수집기 연동 |
| `match` | 점수 연산 (스킬 매칭 + 커밋 활동 증거 + 직군 부합 + 선호 조건 + 최신성) |
| `advisor` | AI 기술 리포트 생성 (AI 장애 시 규칙 기반 알고리즘 폴백), 대시보드 캐시 |
| `notification` | 인앱 알림 전송 및 조회 |
| `taxonomy` | 스킬 표준 분류 및 유의어/동의어 정규화 매핑 |
| `audit` | AI 호출 이력 및 사용 토큰 감사 로그 기록 |
| `digest` | 일일 채용 메일/메시지 파이프라인 (DailyDigestAgent, 08:00 UTC 스케줄러) |
| `agent` | ResumeMatchingAgent — 유사 공고 벡터 검색 및 맞춤형 AI 요약 내러티브 생성 |
| `onboarding` | 디노봇 기반 챗봇 대화형 온보딩 흐름 (목표 설정 → 이력서 등록 → 깃허브 연동 → 완료) |

### 글로벌 공통 모듈

| 모듈 | 역할 책임 |
|---|---|
| `global/ai/harness` | 하네스 엔진 (Harness Engine) — 복잡한 비동기 멀티스텝 AI 워크플로우 오케스트레이션 |
| `global/outbound` | 알림 채널 라우터 (Discord 웹훅 발송 및 Telegram 직접 연동) |

---

## 핵심 엔지니어링 도전 과제 및 해결 스토리 (Key Engineering Challenges)

### 🛠️ 1. 비동기 이벤트 체인에서의 트랜잭션 경계 경합 조건 (Race Conditions) 해결
* **배경:** 본 애플리케이션은 Spring `ApplicationEvents` 패턴을 활용하여 도메인 간의 직접 결합을 방지하고 비동기 비즈니스 흐름을 처리하는 **모듈러 모놀리스 아키텍처**를 따릅니다. 예를 들어, 사용자가 이력서를 업로드하면 `ResumeUploadedEvent`가 발행되고 백그라운드 스레드에서 AI 스킬 추출 프로세스가 구동됩니다.
* **문제:** 초기 구현 시, HTTP 요청을 처리하는 부모 스레드의 데이터베이스 트랜잭션이 최종 커밋(Commit)되기 전에 비동기 백그라운드 스레드에서 즉시 조회를 시도했습니다. 이로 인해 타이밍 이슈가 발생하여 데이터베이스에서 신규 이력서 데이터를 찾지 못하는 조회 누락(`EntityNotFoundException` / Stale Read) 장애가 발생했습니다.
* **해결:** 기본 `@EventListener` 대신 Spring의 `@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)`를 도입했습니다. 이를 통해 이벤트를 발행한 부모 트랜잭션이 완전히 성공적으로 데이터베이스에 커밋된 이후에만 비동기 스레드가 작동하도록 실행 시점을 지연시켰습니다. 추가적으로 Redis 분산 락(`lock:resume-analysis:{userId}:{resumeId}`)을 연동하여 동일 자원에 대한 다중 분석 요청의 경쟁 상태를 방지하고 스레드 간 데이터 정합성을 완벽하게 보장했습니다.
* **관련 문서:** [ADR-005: Spring ApplicationEvents 및 스레딩 모델](./docs/adr/ADR-005-spring-application-event.ko.md) 및 [ADR-006: 모듈러 모놀리스 아키텍처 설계](./docs/adr/ADR-006-modular-monolith.ko.md)

### ⚡ 2. 하이브리드 관계형-NoSQL 저장소 분산 구조에서의 논리적 데이터 무결성 보장
* **배경:** CareerOS는 트랜잭션 안전성과 보안 계정이 요구되는 도메인에는 PostgreSQL을, 대용량 채용 정보/스킬 지식 그래프/적합도 매칭 결과와 같이 구조가 유연하고 비정형인 데이터는 MongoDB를 사용하는 하이브리드 데이터베이스 구조를 채택했습니다.
* **문제:** 물리적인 외래 키(Foreign Key) 제약 조건이 관계형 DB(PostgreSQL)와 NoSQL(MongoDB) 사이에는 존재하지 않습니다. 따라서 사용자가 회원 탈퇴를 진행할 경우 PostgreSQL의 회원 정보는 삭제되지만, MongoDB에 분산 저장되어 있던 후보자 그래프, 이력서 파일 메타데이터, 매칭 히스토리 데이터가 고아(Orphaned) 레코드로 남아 전체 시스템의 무결성이 깨지는 위험이 있었습니다.
* **해결:** 애플리케이션 레이어에서 트랜잭션 오케스트레이션 서비스와 비동기 데이터 정리 이벤트를 구현했습니다. 사용자가 탈퇴를 요청하면 PostgreSQL에서는 계정 상태를 `DEACTIVATED`로 변경하는 소프트 딜리트(Soft Delete) 처리를 진행합니다. 이후 `UserDeletedEvent`를 브로드캐스트하여 백그라운드 워커 큐를 통해 MongoDB에 적재되어 있던 후보자 정보 정리, 북마크 해제, AWS S3 이력서 오브젝트의 비동기 영구 삭제 처리를 순차 실행합니다. 또한 API 게이트웨이 보안 필터 단계에서 Redis 캐시 기반 분산 락을 통해 비활성화된 계정의 추가 쓰기 연산을 동적으로 차단하도록 설계했습니다.
* **관련 문서:** [ADR-001: PostgreSQL/MongoDB 하이브리드 저장소 의사결정](./docs/adr/ADR-001-postgresql-mongodb-hybrid.ko.md) 및 [데이터베이스 ERD 명세서](./docs/backend/database/erd.ko.md)

### 🧠 3. 멀티스텝 AI 에이전트의 예외 복구 및 토큰 제한(Token Budget) 관리
* **배경:** 사용자의 이력서와 직무 요구사항을 매칭하는 워크플로우는 컨텍스트 로드, 유사 공고 검색, 배치 스코어링, AI 내러티브 생성 등 고도의 다단계 AI 파이프라인으로 구성되어 있으며, 이는 자체 구축한 하네스 엔진(Harness Engine)에 의해 오케스트레이션됩니다.
* **문제:** 외부 LLM API 호출 과정에서 빈번하게 일어나는 네트워크 레이턴시 초과, API 호출 제한(Rate Limit), 혹은 반환된 JSON 스키마 구조의 파싱 오류로 인해 파이프라인 도중 실패가 발생하면 분석 상태가 `PROCESSING`인 채로 영구히 방치되었습니다. 또한 후보자의 상세 정보 및 대표 저장소 README의 전체 텍스트가 모델의 컨텍스트 창(Context Window)을 초과하여 토큰 예산이 낭비되는 메모리 및 비용 부하가 동반되었습니다.
* **해결:** 
  - 지수 백오프(Exponential Backoff)를 포함한 자동 재시도 기능을 제공하는 `AgentRetryManager`를 설계하고, 지정된 횟수 이상 AI 연산이 연속 실패할 경우 시스템이 자동으로 사전 정의된 규칙 기반 결정론적 매칭 알고리즘으로 즉시 전환되도록 하는 예외 복구 구조(Fallback Policy)를 마련했습니다.
  - 컨텍스트 오버플로우 방지를 위해 `TokenBudgetManager` 및 앞쪽 70%와 뒤쪽 30%의 유의미한 코드 블록만 선택적으로 유지하는 슬라이싱 로직(`SmartTruncationStrategy`)을 적용했습니다. 또한 스텝이 종료되는 즉시 임시 메모리 키를 정리하는 `ContextPruner`를 가동해 가비지 컬렉션을 가속화하고 메모리 최적화를 이뤄냈습니다.
* **관련 문서:** [ADR-004: AI 서비스 추상화 및 게이트웨이 설계](./docs/adr/ADR-004-ai-provider-abstraction.ko.md) 및 [하네스 엔진 컴포넌트 명세](./docs/backend/architecture/system-overview.ko.md#5-하네스-엔진-harness-engine)

---

## 하네스 엔진 (Harness Engine)

`global/ai/harness/`는 기존의 단일 프롬프트 `AiStructuredExtractorImpl` 레이어 위에 구축된 멀티스텝 AI 워크플로우 오케스트레이션 프레임워크입니다. 다음과 같은 강력한 컴포넌트를 포함합니다:

- **AgentPlanner**: 에이전트 인텐트(`AgentIntent`)를 정해진 비즈니스 단계(`List<AgentStep>`)로 변환 (`app.harness.planner=llm` 설정을 통해 동적 LLM 플래너로 스왑 가능)
- **AgentWorkflowEngine**: 단계별 순차 실행 및 스텝 간 컨텍스트 전달 (`AgentContext` 불변 객체 누적 관리)
- **AgentRetryManager**: 일시적 API 오류 발생 시 `AiFallbackPolicy`에 위임하여 스마트 재시도 수행
- **AgentEvaluator**: AI의 아웃풋 스키마 유효성을 `AiJsonParser`를 통해 매 스텝마다 실시간 검증
- **HarnessLogger**: 고유 실행 ID(`runId`)를 MDC에 전파하고 `AuditService`에 로깅 연동
- **TokenBudgetManager**: 각 단계별 글자 수 예산 제한; 입력 한도 초과 시 `SmartTruncationStrategy`가 문맥 유실 없이 앞부분 70% + 뒷부분 30%를 슬라이싱
- **ContextPruner**: 임시 중간 결과 데이터를 워크플로우 종료 시 가비지 컬렉션하여 메모리 낭비 방지

모든 구성 요소는 인터페이스로 설계되어 있어, `@Primary` 또는 `@ConditionalOnProperty` 애노테이션을 통해 손쉽게 구현체를 변경할 수 있습니다.

### 에이전트 목록

| 에이전트 | 인텐트 종류 | 수행 단계 (Steps) |
|---|---|---|
| `DailyDigestAgent` | `DAILY_DIGEST` | 신규 공고 로드 → 대상 사용자 점수 계산 → 중복 제거 → 포맷 변환 → 알림 채널 전송 |
| `ResumeMatchingAgent` | `RESUME_MATCHING` | 사용자 이력 로드 → 유사 공고 검색 → 다량 공고 배치 스코어링 → AI 내러티브 설명 생성 |
| `OnboardingAgent` | `ONBOARDING` | 선호 직군 검증 → 이력서 텍스트 스캔 → 대표 레포 Readme 스캔 → 최초 후보자 그래프 구축 |

### GitHub 분석 레포지토리 우선순위 전략

`domain/github/strategy/`는 `HybridRepoSelectionStrategy`를 통해 세 가지 검색 전략을 조합합니다:

1. `UserDesignatedStrategy` — 사용자가 디스코드 온보딩 중 직접 입력한 대표 저장소 (가장 높은 우선순위)
2. `PinnedRepoStrategy` — GitHub GraphQL API로 조회된 Pinned 저장소 (최대 6개)
3. `HeuristicRepoStrategy` — README 존재 유무, 최근 커밋일, Star 개수, 의존성 파일(package.json 등) 가중치를 기반으로 자동 채점된 저장소 (최대 9개)

하이브리드 전략을 거쳐 최종적으로 중복 제거된 최대 15개의 저장소에 대해서만 동기화 분석을 진행합니다.

---

## 디노봇 (dinobot) 연동

CareerOS는 일일 공고 정보 및 온보딩 이벤트를 Discord 챗봇 프레임워크인 [dinobot](https://github.com/leebeanbin/dinobot)에 연동하여 알림을 보냅니다.

### 데이터 연동 흐름

```
CareerOS DailyDigestAgent
  └── PostToWebhookStep
        └── NotificationChannelRouter
              ├── DiscordWebhookChannel  → POST dinobot /careeros/jobs/daily
              └── TelegramNotificationChannel  → Telegram Bot API 직접 호출
```

### 필수 설정 정보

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

자세한 연동 명세서는 `docs/specs/` 내에 존재하며, 봇 측 구현은 [dinobot 레포지토리](https://github.com/leebeanbin/dinobot)를 참고하십시오.

---

## 시작 가이드 (Getting Started)

### 필수 환경 요소

- Docker & Docker Compose
- Java 17
- OpenAI-compatible 혹은 Anthropic API Key

### 1. 인프라 컨테이너 실행

```bash
docker compose up -d
```

로컬 개발에 필요한 MongoDB 7.0, Redis 7.2, PostgreSQL 15가 활성화됩니다.

### 2. 로컬 개발 환경 설정

`src/main/resources/application-local.yml` 파일을 작성하여 로컬 세팅을 주입합니다:

```yaml
app:
  security:
    enabled: false   # 로컬에서 귀찮은 JWT 인증 필터를 생략
  ai:
    provider: mock   # API 크레딧 아끼기 위해 mock 서비스 사용 (실제 호출하려면 openai/claude 지정)
    api-key: ${AI_API_KEY:}
  storage:
    type: local
```

또는 직접 환경 변수로 바인딩할 수 있습니다:

```bash
export AI_PROVIDER=openai
export AI_API_KEY=sk-...
export JWT_SECRET=your-32-byte-secret-here-must-be-long-secret-key
```

### 3. 애플리케이션 빌드 및 실행

```bash
./gradlew bootRun --args='--spring.profiles.active=local'
```

### 4. 테스트 코드로 검증

```bash
./gradlew test
```

테스트는 Testcontainers 라이브러리를 통해 MongoDB와 PostgreSQL 임시 컨테이너를 가상으로 띄워 구동하므로, 로컬 인프라가 켜져 있지 않아도 독자 실행됩니다.

---

## 보안 및 권한 정책 (Security)

`/api/v1/**` 모든 API 경로는 HTTP 헤더에 `Authorization: Bearer <access_token>` (JWT)을 요구합니다.  
- **인증 통과 예외 경로**: 회원가입/로그인인 `/api/v1/auth/**`와 헬스 체크 경로인 `/actuator/health`.  
- **관리자 전용 경로**: 헤더에 주입된 토큰의 Claim에 `ADMIN` 역할이 포함되어야 접근할 수 있습니다.

인증되지 않은 사용자가 요청할 경우 즉시 실패 응답을 반환합니다:  
`401 {"status":"ERROR","code":"E002","message":"인증이 필요합니다."}`.

---

## API 레퍼런스 (API References)

모든 API 응답은 통일된 래퍼 객체(`ApiResponse<T>`)로 반환됩니다. 각 도메인별 상세 엔드포인트 명세, 쿼리 필터 및 요청/응답 스펙은 아래 백엔드 API 명세서 인덱스에서 확인하실 수 있습니다:

📖 **[백엔드 API 상세 명세서 전체 인덱스 ➔](./docs/backend/README.ko.md)**

* **인증 및 사용자 API** ([인증 및 사용자 명세](./docs/backend/api/auth.ko.md)) &mdash; 회원가입, 로그인, JWT 액세스/리프레시 토큰 교환 및 계정 관리.
* **이력서 및 후보자 그래프 API** ([이력서 명세](./docs/backend/api/resume.ko.md) / [후보자 명세](./docs/backend/api/candidate.ko.md)) &mdash; PDF 이력서 업로드, OCR 텍스트 분석, AI 스킬 지식 그래프 빌드.
* **GitHub 동기화 및 스킬 증거 API** ([GitHub 명세](./docs/backend/api/github.ko.md)) &mdash; OAuth 대표 저장소 코드 기여도 분석 및 스킬 검증 로깅.
* **공고 검색 및 매칭 적합도 연산 API** ([공고 명세](./docs/backend/api/job.ko.md) / [매칭 명세](./docs/backend/api/match.ko.md)) &mdash; Atlas 벡터 검색 기반 유사 공고 매칭 및 적합도 스코어 상세 내러티브 분석.
* **AI 어드바이저 및 시스템 알림 API** ([어드바이저 명세](./docs/backend/api/advisor.ko.md) / [알림 명세](./docs/backend/api/notification.ko.md)) &mdash; 다단계 AI 기술 분석 보고서 발행, 자동 실패 대비 시스템 탑재 및 실시간 인앱 알림 발송.

---

## AI 서비스 환경 설정 (AI Configuration)

```yaml
app:
  ai:
    provider: openai   # openai | claude | mock 중 선택
    api-key: ${AI_API_KEY}
    base-url: https://api.openai.com/v1
    model:
      extraction: gpt-4o-mini
      advisor: gpt-4o
```

- `openai`: OpenAI 호환 스키마 제공 프로바이더 전체 지원 (Ollama, DeepSeek, Gemini 등과도 호환 작동)
- `claude`: Anthropic 메세지 엔드포인트 지원
- `mock`: 테스트 환경에서 무조건 호출하는 가상 Stub 클래스

AI 호출 레이어는 네트워크 장애 재시도 정책, JSON 스키마 자동 포맷 검증기 및 AI 오류 대비 규칙 기반 리포트 생성 폴백 로직을 갖추고 있습니다.

---

## 매치 적합도 연산 공식 (Match Scoring)

적합도 점수는 AI의 주관이 섞이지 않도록 백엔드에서 0에서 100 사이로 결정론적으로 연산됩니다:

![Match Score Breakdown](docs/assets/match-score-breakdown.png)

| 구성 컴포넌트 | 반영 비중 | 점수 추출 출처 |
|---|---|---|
| 스킬 적합도 (Skill match) | 45% | 사용자의 이력서 + 깃허브 분석 스킬 목록과 공고의 필수 스킬 부합도 |
| 증거 보너스 (Evidence) | 25% | 스킬을 실제로 활용했는지 깃허브 기여(코드 변경량 등)로 검증된 스킬 점수 |
| 직군 적합도 (Role fit) | 15% | 후보자가 선호하는 대표 개발 직군과 채용 공고 직군의 부합도 |
| 선호 조건 부합 (Preferences) | 10% | 근무 지역(국가), 원격 근무 여부, 고용 형태의 부합도 |
| 최신성 보정 (Freshness) | 5% | 30일 이내에 게시된 최근 공고일수록 가산 점수 부여 |

추천 적합도 점수가 70점 이상인 경우 `Strong Match`로 분류되어 사용자에게 `STRONG_MATCH_FOUND` 인앱 알림을 발송합니다.

---

## HTTP 테스트 파일 (HTTP Test Files)

`/http/` 경로에는 모든 API 엔드포인트를 직접 요청해볼 수 있는 `.http` 파일이 준비되어 있습니다. IntelliJ HTTP Client 혹은 VS Code REST Client 확장 프로그램과 호환됩니다.

`http/http-client.env.json` 파일을 생성하여 `baseUrl`과 테스팅용 `accessToken`을 채워두고 요청을 발송하면 됩니다.

---

## 프로젝트 기술 위키 (Project Knowledge Base)

`/wiki/` 디렉토리에는 시스템 도메인 스펙, 구조 설계 의사결정 이력(ADR), AI 프롬프트 가이드, 구현 컨벤션 문서가 잘 정리되어 있어, 신규 개발자뿐만 아니라 LLM Agent가 개발 컨텍스트를 로드할 때 장기 기억 장치로써 기능하도록 정적 위키로 구성되어 있습니다.

- [wiki/index.md](wiki/index.md) — 전체 개발 위키 인덱스 페이지
- [wiki/agent-tasks.md](wiki/agent-tasks.md) — 에이전트 인텐트별 파일 라우팅 테이블
- [wiki/backend/ai.md](wiki/backend/ai.md) — AI 프로바이더 구조 및 가이드, 프롬프트 엔지니어링, 폴백 원칙
- [wiki/backend/matching.md](wiki/backend/matching.md) — 적합도 점수 연산 공식 및 데이터 가중치 정의서
- [wiki/backend/advisor.md](wiki/backend/advisor.md) — 요약 AI 보고서 및 진단 대시보드 데이터 수립 흐름도

---

## 라이선스 (License)

본 프로젝트의 코드는 비공개(Private) 상태이며, 저작권은 소유자에게 있습니다. 무단 도용 및 복제를 엄격히 금지합니다.

---

📖 **[문서 순차적으로 읽기 시작하기 (책 형식) ➔](./docs/README.ko.md)**

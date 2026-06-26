# CareerOS 백엔드 아키텍처 개요

🌐 [English](./system-overview.md) | **한국어**

## 1. 전체 시스템 구성

![System Architecture Diagram](../../assets/system-architecture.png)

CareerOS는 **Spring Boot 3.3 기반 모듈러 모놀리스**입니다.  
단일 애플리케이션 프로세스 안에서 도메인을 패키지로 분리하고, 도메인 간 결합을 **Spring ApplicationEvent**로 느슨하게 연결합니다.

> [!IMPORTANT]
> **패키지 분리 및 느슨한 결합**: 모듈러 모놀리스 아키텍처 규칙에 따라 도메인 간의 직접적인 서비스 빈 주입 및 영속성 레이어 조인은 금지됩니다. 도메인 간 통신은 오직 `ApplicationEvent`를 발행하고 소비하는 구조로만 설계해야 합니다.

```mermaid
graph TB
    subgraph Client["클라이언트"]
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
            AOP[LoggingAspect<br/>PII 마스킹]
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

    subgraph INFRA["인프라"]
        PG[(PostgreSQL 15<br/>users)]
        MONGO[(MongoDB 7.0<br/>22개 컬렉션)]
        REDIS[(Redis 7.2<br/>캐시 / 큐 / 락)]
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

---

## 2. Layered Architecture

모든 도메인은 동일한 레이어 구조를 따릅니다.

```
domain/{domain}/
  controller/    — @RestController, @RequestMapping, HTTP ↔ DTO 변환
  service/       — 비즈니스 로직 인터페이스 (XxxService)
  service/impl/  — 구현체 (XxxServiceImpl)
  repository/    — 포트 인터페이스 (XxxRepository)
  repository/    — 어댑터 (MongoXxxRepository, JpaXxxRepository)
  entity/        — 도메인 객체 (@Document, @Entity)
  dto/           — Request / Response DTO (record)
  event/         — 도메인 이벤트 (record)

global/
  common/        — ApiResponse, CursorResponse, CursorEncoder, EnumUtils
  security/      — JwtAuthenticationFilter, JwtTokenProvider, RedisTokenRepository
  exception/     — GlobalExceptionHandler, DomainException, ErrorCode
  lock/          — @DistributedLock, LockManager (Redis Lua)
  ai/            — AiClient, EmbeddingClient, AiStructuredExtractor, Harness Engine
  storage/       — FileStorage (local / S3)
  aop/           — LoggingAspect (PII 마스킹)
  config/        — SecurityConfig, DataInitializer, AsyncConfig
  outbound/      — NotificationChannelRouter, DiscordWebhookChannel
```

### 의존 방향 규칙

```
Controller → Service → Repository → Entity
                    ↘ (외부 서비스: AiClient, FileStorage, RedisQueueConsumer)

글로벌 → 도메인 의존 금지
도메인 → 도메인 직접 의존 금지 (이벤트로 결합)
```

---

## 3. 인증 플로우 (JWT Rotation)

```mermaid
sequenceDiagram
    participant C as Client
    participant F as JwtAuthFilter
    participant AC as AuthController
    participant AS as AuthService
    participant R as RedisTokenRepository
 
    Note over C,R: 회원가입 / 로그인
    C->>AC: POST /api/v1/auth/login {email, password}
    AC->>AS: login(email, password)
    AS->>AS: BCrypt.verify(password, hash)
    AS->>R: saveRefreshToken(userId, uuid)
    AS->>R: saveAccessToken(userId, jwt)
    AS-->>AC: {accessToken, userId}
    AC-->>C: 200 {accessToken} + Set-Cookie: refreshToken(httpOnly)

    Note over C,R: API 요청
    C->>F: GET /api/v1/users/me + Authorization: Bearer {jwt}
    F->>F: JwtTokenProvider.validateToken(jwt)
    F->>F: extractUserId(jwt) → SecurityContext 설정
    F-->>C: X-User-Id 헤더 주입 후 Controller 진입

    Note over C,R: 토큰 갱신
    C->>AC: POST /api/v1/auth/reissue + Cookie: refreshToken
    AC->>AS: reissue(refreshToken)
    AS->>R: findUserIdByRefreshToken(token)
    AS->>R: isRefreshTokenValid(userId, token)
    AS->>R: deleteRefreshToken(userId)
    AS->>R: saveRefreshToken(userId, newUuid)
    AS-->>AC: {newAccessToken}
    AC-->>C: 200 {newAccessToken} + Set-Cookie: newRefreshToken

    Note over C,R: 로그아웃
    C->>AC: POST /api/v1/auth/logout
    AC->>AS: logout(userId)
    AS->>R: deleteAll(userId)
    AC-->>C: 200 + Set-Cookie: refreshToken(maxAge=0)
```

**보안 규칙:**
- accessToken: JWT (1h TTL), Redis에 저장 (`access:{userId}`)
- refreshToken: UUID (7d TTL), httpOnly Cookie + Redis (`refresh:{token}`)
- 로그아웃 후 구 refreshToken으로 reissue 시도 → Redis 키 없음 → 401
- `/actuator/**`, `/internal/**` → localhost IP만 허용 (`hasIpAddress`)

> [!IMPORTANT]
> **토큰 블랙리스트 & 화이트리스트 검증 규칙**: `JwtAuthenticationFilter`는 JWT 서명 검증뿐만 아니라 Redis의 `access:{userId}` 키 존재 여부를 확인(화이트리스트 검증)합니다. 로그아웃이 완료되거나 만료된 토큰은 Redis에서 즉각 삭제되므로, 유효 기간이 남은 토큰이라도 즉시 무효화됩니다.

---

## 4. 이력서 분석 플로우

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

    Note over EL,W: 비동기 (AFTER_COMMIT)
    EL->>Q: LPUSH queue:resume-analysis {resumeId, userId, traceId}

    W->>Q: RPOP queue:resume-analysis
    W->>RS: analyze(userId, resumeId)
    RS->>RS: @DistributedLock(lock:resume-analysis:{userId}:{resumeId})
    RS->>RS: resume.startAnalysis() (status=ANALYZING)
    RS->>FS: retrieve(storagePath) → bytes
    RS->>RS: PdfTextExtractor.extract(bytes)
    alt 텍스트 추출 실패
        RS->>RS: OcrTextExtractor.extract(bytes) [폴백]
    end
    RS->>AI: analyzeResume(text) → ResumeAnalysisResult
    RS->>RS: ResumeAnalysisValidator.validate(result)
    RS->>RS: resume.markAnalyzed(result) (status=ANALYZED)
    RS->>RS: publishEvent(ResumeAnalyzedEvent)

    Note over W,AI: 이벤트 체인 (AFTER_COMMIT)
    RS->>RS: CandidateGraphBuilder.rebuild(userId)
    RS->>RS: publishEvent(CandidateGraphUpdatedEvent)
    RS->>RS: MatchEventListener → 재계산 큐잉
```

---

## 5. AI 처리 플로우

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
        alt 성공
            AC-->>AE: {content, tokens_used}
            AE->>JP: parse(rawJson) → ResumeAnalysisResult
            JP->>JP: strip markdown fences
            JP->>JP: ObjectMapper(lenient) deserialize
            alt INVALID_JSON
                AE->>AE: 재시도 (stricter JSON prompt 추가)
            end
        else RATE_LIMIT
            AE->>AE: exponential backoff → 재시도
        else TIMEOUT / PROVIDER_ERROR
            AE->>AE: 재시도
        end
        AE->>AS: recordAiCall(history) [예외 삼킴]
    end
    alt 모든 재시도 실패
        AE-->>S: throw DomainException(RESUME_ANALYSIS_FAILED)
    else 성공
        AE-->>S: ResumeAnalysisResult
    end
```

**AI 모델 라우팅:**

| 유스케이스 | 모델 | 설정 키 |
|-----------|------|---------|
| 이력서 추출 | gpt-4o-mini | `app.ai.model.extraction` |
| 어드바이저 | gpt-4o | `app.ai.model.advisor` |
| Digest 내러티브 | gpt-4o | `app.harness.model-map.generate-narrative` |
| 임베딩 | text-embedding-3-small | `app.ai.model.embedding` |

---

## 6. Worker / Queue 아키텍처

모든 비동기 작업은 **Redis LPUSH/RPOP 큐 패턴**으로 처리합니다.

```mermaid
graph LR
    subgraph "이벤트 리스너 (AFTER_COMMIT)"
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

**MDC 전파:**
- HTTP 요청 시 `JwtAuthFilter`가 `traceId`(UUID), `userId` MDC 설정
- 이벤트 리스너가 큐에 enqueue 시 `{payload, traceId, userId}` 직렬화
- Worker가 메시지 수신 후 MDC 복원 → 로그에서 요청-작업 추적 가능

**에러 처리:**
- `ack`: 처리 완료 (성공 or 최종 실패) → RPOP 후 재처리 없음
- `nack`: 재큐잉 (RPUSH to tail) → 재시도 루프 처리 필요

---

## 7. 이벤트 흐름 전체도

```mermaid
flowchart TD
    SIGNUP[회원가입] -->|UserCreatedEvent| CG_INIT[CandidateGraph 초기화]

    RESUME_UP[이력서 업로드] -->|ResumeUploadedEvent| ANALYSIS_Q[분석 큐]
    ANALYSIS_Q --> RESUME_AI[AI 분석]
    RESUME_AI -->|ResumeAnalyzedEvent| REBUILD1[CandidateGraph rebuild]

    GITHUB_CON[GitHub 연결] -->|GithubConnectedEvent| SYNC_Q[동기화 큐]
    GITHUB_SYNC[GitHub 동기화] -->|GithubSyncedEvent| REBUILD2[CandidateGraph rebuild]

    REBUILD1 -->|CandidateGraphUpdatedEvent| MATCH_STALE[Match STALE 마킹]
    REBUILD2 -->|CandidateGraphUpdatedEvent| MATCH_STALE
    MATCH_STALE --> MATCH_Q[재계산 큐]

    JOB_COLLECT[공고 수집] -->|RawJobCollectedEvent| NORM_Q[정규화 큐]
    NORM_Q --> JOB_AI[AI 정규화 + 임베딩]
    JOB_AI -->|JobNormalizedEvent| MATCH_STALE2[관련 Match STALE]
    MATCH_STALE2 --> MATCH_Q

    MATCH_Q --> CALC[점수 계산<br/>MatchCalculator]
    CALC -->|MatchCalculatedEvent| CACHE_EVICT[Match 캐시 무효화]
    CALC -->|StrongMatchFoundEvent| NOTIF[인앱 알림 생성]
    CALC -->|AdvisorReportRequestedEvent| ADVISOR_Q[어드바이저 큐]

    ADVISOR_Q --> ADVISOR_AI[AI 어드바이저 리포트<br/>+ RuleBased 폴백]
    ADVISOR_AI -->|AdvisorReportGeneratedEvent| ADVISOR_CACHE[어드바이저 캐시 갱신]
    ADVISOR_AI -->|AdvisorReportGeneratedEvent| NOTIF2[주간 리포트 알림]
```

---

## 8. 스케줄러 목록

| 클래스 | Cron / 주기 | 동작 | 활성화 조건 |
|--------|------------|------|------------|
| `JobCollectionScheduler` | 각 소스별 cron (`*/30m`, `*/60m`, `*/6h`) | 소스별 공고 수집 | 항상 활성 |
| `JobExpiryScheduler` | `0 0 2 * * *` (매일 02:00) | consecutiveMissingRuns 임계치 초과 공고 EXPIRED | 항상 활성 |
| `MatchCleanupScheduler` | `0 30 3 * * *` (매일 03:30) | EXPIRED 공고의 Match 삭제 | 항상 활성 |
| `DailyDigestScheduler` | `0 0 8 * * *` (매일 08:00 UTC) | DailyDigestAgent 실행 | `app.digest.scheduler.enabled=true` |
| `WeeklyReportScheduler` | `0 0 0 * * MON` (매주 월요일) | 전체 사용자 어드바이저 리포트 생성 | 항상 활성 |
| `ResumeAnalysisWorker` | fixedDelay=1000ms | queue:resume-analysis 소비 | 항상 활성 |
| `GithubSyncWorker` | fixedDelay=1000ms | queue:github-sync 소비 | 항상 활성 |
| `JobNormalizationWorker` | fixedDelay=500ms | queue:job-normalization 소비 | 항상 활성 |
| `MatchRecalculationWorker` | fixedDelay=2000ms | queue:match-recalculation 소비 | 항상 활성 |
| `AdvisorReportWorker` | fixedDelay=? | queue:advisor-report 소비 | 항상 활성 |

---

## 9. 배포 구성 (Docker Compose 기준)

```mermaid
graph TB
    subgraph LOCAL["docker-compose 로컬 개발"]
        PG[PostgreSQL 15<br/>:5432]
        MONGO[MongoDB 7.0<br/>:27017]
        REDIS[Redis 7.2<br/>:6379]
    end

    subgraph APP["Spring Boot App :8080"]
        CAREEROS[CareerOS]
    end

    subgraph EXT["외부 서비스"]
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

**환경별 설정:**

| 항목 | 로컬 (`application-local.yml`) | 운영 |
|------|-------------------------------|------|
| AI | `provider: mock` (stub) | `provider: openai` |
| 파일 저장소 | `type: local` | `type: s3` |
| 보안 | `security.enabled: false` | `security.enabled: true` |
| Digest 스케줄러 | `enabled: false` | `enabled: true` (단일 인스턴스) |
| JWT Secret | 개발용 임시값 | 환경변수 `JWT_SECRET` |

**주요 환경변수:**

```
JWT_SECRET              — 32바이트 이상 비밀 키
AI_PROVIDER             — openai | mock
AI_API_KEY              — OpenAI API 키
BEANLLM_URL             — AI 프록시 URL
DINOBOT_BASE_URL        — dinobot 웹훅 URL
DINOBOT_WEBHOOK_SECRET  — 웹훅 인증 시크릿
DIGEST_SCHEDULER_ENABLED — true (운영 단일 인스턴스)
```

> [!WARNING]
> **운영 환경 보안 및 스케줄러 설정**: 프로덕션 배포 시 `JWT_SECRET` 및 `AI_API_KEY`는 절대 소스 코드나 환경 설정 파일에 노출하지 말고 ECS Task Definition의 AWS Secrets Manager 연동을 통해 동적으로 주입해야 합니다. 또한, 중복 알림 방지를 위해 `DailyDigestScheduler`는 단 하나의 인스턴스에서만 활성화되도록 제어해야 합니다.

---

## 10. 관찰 가능성 (Observability)

| 항목 | 구현 |
|------|------|
| 트레이스 ID | MDC `traceId` (UUID per request), `X-Trace-Id` 헤더 전달 |
| 구조화 로그 | Logback JSON 포맷, `userId` + `traceId` 포함 |
| PII 마스킹 | `LoggingAspect` — `password`, `token`, `email` 자동 스크럽 |
| 메트릭 | Micrometer + Prometheus (`careeros.match.calculation.total`, `careeros.ai.call.total` 등) |
| 헬스체크 | `/actuator/health` (public), `/actuator/**` (IP restricted) |

---

[◀ 이전 (백엔드 인덱스)](../README.ko.md) | [다음 (ERD 명세서) ▶](../database/erd.ko.md)

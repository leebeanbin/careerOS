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

도메인 주도 설계(DDD)를 따르며, [openFinance](https://github.com/leebeanbin/openFinance) 프로젝트 구조를 모델로 합니다.

### 🗺️ 시스템 아키텍처
![System Architecture Diagram](docs/assets/system-architecture.png)

### 🔄 비동기 이벤트 흐름
![Async Event Flow](docs/assets/event-flow.png)

### ⚙️ 큐 & 워커 아키텍처
![Queue + Worker Architecture](docs/assets/queue-architecture.png)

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

## API 개요 (API Overview)

모든 성공적인 API 응답은 `ApiResponse<T>` 포맷을 리턴합니다:

```json
{ "status": "SUCCESS", "message": "...", "data": { ... } }
```

실패 시 응답은 `{ "status": "ERROR", "code": "에러코드", "message": "에러원인" }` 형태입니다.

HTTP 상태 코드 계약: 리소스 생성 `201` · 비동기 작업 수락 `202` · 리턴 데이터 없음 `204` · 일반 성공 `200`.

### 인증 관련 (Auth)

| HTTP 메서드 | 상태코드 | 경로 | 설명 |
|---|---|---|---|
| POST | 201 | `/api/v1/auth/signup` | 사용자 회원가입 |
| POST | 200 | `/api/v1/auth/login` | 로그인 및 액세스+리프레시 토큰 발급 |
| POST | 200 | `/api/v1/auth/reissue` | 리프레시 토큰을 이용한 액세스 토큰 재교환 (Cookie 사용) |
| POST | 200 | `/api/v1/auth/logout` | 토큰 폐기 및 로그아웃 |

### 사용자 (User)

| HTTP 메서드 | 상태코드 | 경로 | 설명 |
|---|---|---|---|
| GET | 200 | `/api/v1/users/me` | 내 프로필 정보 조회 |
| PATCH | 200 | `/api/v1/users/me` | 프로필 업데이트 |
| DELETE | 204 | `/api/v1/users/me` | 계정 비활성화 (Soft Delete) |

### 이력서 (Resume)

| HTTP 메서드 | 상태코드 | 경로 | 설명 |
|---|---|---|---|
| POST | 201 | `/api/v1/resumes` | 이력서 PDF 파일 업로드 (multipart/form-data) |
| GET | 200 | `/api/v1/resumes` | 등록한 이력서 목록 |
| GET | 200 | `/api/v1/resumes/{id}` | 특정 이력서 상세 정보 |
| GET | 200 | `/api/v1/resumes/{id}/analysis` | AI 기반 스킬/학력 추출 분석 결과 |
| GET | 200 | `/api/v1/resumes/{id}/layout-review` | AI 기반 이력서 레이아웃 피드백 |
| GET | 200 | `/api/v1/resumes/{id}/download` | 업로드했던 원본 PDF 다운로드 |
| PATCH | 200 | `/api/v1/resumes/{id}/active` | 메인 기본 분석 이력서로 설정 |
| DELETE | 204 | `/api/v1/resumes/{id}` | 이력서 삭제 |

### 후보자 정보 (Candidate)

| HTTP 메서드 | 상태코드 | 경로 | 설명 |
|---|---|---|---|
| GET | 200 | `/api/v1/candidates/me/graph` | 후보자 프로필 그래프 (스킬 맵 + 연동 커밋 증거) |
| GET | 200 | `/api/v1/candidates/me/preferences` | 직군, 국가, 원격 여부 등 취업 선호사항 조회 |
| PATCH | 200 | `/api/v1/candidates/me/preferences` | 취업 선호사항 정보 변경 |

### GitHub 연동

| HTTP 메서드 | 상태코드 | 경로 | 설명 |
|---|---|---|---|
| POST | 201 | `/api/v1/github/connect` | GitHub 계정 연동 (모드: `oauth` 또는 `public` 단순 아이디 조회) |
| GET | 200 | `/api/v1/github/profile` | 연동한 GitHub 프로필 정보 |
| DELETE | 204 | `/api/v1/github/connect` | GitHub 계정 연동 해제 |
| POST | 202 | `/api/v1/github/sync` | 내 원격 레포지토리 커밋 기여분 동기화 분석 지시 (비동기) |
| GET | 200 | `/api/v1/github/sync/{syncId}` | 동기화 진행률 / 상태 확인 |
| GET | 200 | `/api/v1/github/repositories` | 기여로 분석된 리포지토리 목록 |
| PATCH | 200 | `/api/v1/github/repositories/{id}` | 특정 리포지토리를 스킬 계산에 반영/제외하도록 설정 변경 |

### 공고 검색 및 관리 (Jobs)

| HTTP 메서드 | 상태코드 | 경로 | 설명 |
|---|---|---|---|
| GET | 200 | `/api/v1/jobs` | 커서 기반 채용 공고 검색 (키워드, 직군, 국가, 원격 형태, 벡터 유사도 등 필터 지원) |
| GET | 200 | `/api/v1/jobs/{id}` | 특정 공고 상세 조회 (내 이력서 점수도 함께 조회됨) |
| GET | 200 | `/api/v1/jobs/{id}/similar` | 현재 공고와 유사한 공고 목록 추천 (벡터 서치 연동) |
| POST | 200 | `/api/v1/jobs/{id}/apply-click` | 사용자의 지원하기 링크 클릭 수집 및 실제 지원 URL 반환 |
| POST | 201 | `/api/v1/jobs/{id}/save` | 채용 공고 북마크(저장) |
| DELETE | 204 | `/api/v1/jobs/{id}/save` | 북마크 해제 |
| GET | 200 | `/api/v1/jobs/saved` | 내가 북마크한 공고 전체 목록 |

### 매칭 적합도 (Matching)

| HTTP 메서드 | 상태코드 | 경로 | 설명 |
|---|---|---|---|
| GET | 200 | `/api/v1/matches` | 나에게 잘 맞는 매칭 탑 목록 (성능 최적화 위해 Redis 30분 캐시) |
| GET | 200 | `/api/v1/matches/{id}` | 매칭 적합도 상세 (상세 가중치 점수 분해 및 맞춤형 텍스트 분석 설명) |
| PATCH | 204 | `/api/v1/matches/{id}/hide` | 이 매칭 결과를 목록에서 숨김 처리 |

### 어드바이저 (Advisor)

| HTTP 메서드 | 상태코드 | 경로 | 설명 |
|---|---|---|---|
| POST | 202 | `/api/v1/advisor/report` | AI 이력서 분석 종합 어드바이저 리포트 생성 요청 (비동기) |
| GET | 200 | `/api/v1/advisor/dashboard` | 최신 어드바이저 요약 캐시 대시보드 조회 (Redis 1시간 캐시) |
| GET | 200 | `/api/v1/advisor/reports` | 이전에 생성된 리포트 전체 히스토리 (커서 페이징) |
| GET | 200 | `/api/v1/advisor/reports/{id}` | 특정 리포트 상세 보기 |

### 알림 (Notifications)

| HTTP 메서드 | 상태코드 | 경로 | 설명 |
|---|---|---|---|
| GET | 200 | `/api/v1/notifications` | 수신된 시스템 알림 목록 (커서 페이징) |
| PATCH | 204 | `/api/v1/notifications/{id}/read` | 특정 알림 읽음 처리 |
| PATCH | 204 | `/api/v1/notifications/read-all` | 모든 알림 전체 읽음 처리 |
| DELETE | 204 | `/api/v1/notifications/{id}` | 특정 알림 영구 삭제 |

### 스킬 분류 정보 (Taxonomy)

| HTTP 메서드 | 상태코드 | 경로 | 설명 |
|---|---|---|---|
| GET | 200 | `/api/v1/taxonomy/skills` | 시스템 내 등록된 전체 스킬 사전 데이터 조회 |
| GET | 200 | `/api/v1/taxonomy/roles` | 전체 표준 채용 역할 군 카테고리 데이터 조회 |

### 관리자 API (ADMIN 역할 필요)

| HTTP 메서드 | 상태코드 | 경로 | 설명 |
|---|---|---|---|
| GET | 200 | `/api/v1/users` | 가입한 사용자 관리 목록 (상태/키워드 검색 페이징) |
| GET | 200 | `/api/v1/users/{userId}` | 사용자 상세 계정 정보 |
| PATCH | 200 | `/api/v1/users/{userId}/role` | 사용자 권한(USER/ADMIN) 변경 |
| PATCH | 200 | `/api/v1/users/{userId}/status` | 사용자 활동 상태(ACTIVE/DEACTIVATED) 변경 |
| POST | 201 | `/api/v1/jobs` | 신규 채용 공고 관리자 권한 직접 등록 |
| GET | 200 | `/api/v1/jobs/admin` | 전체 공고 관리자 필터용 조회 (수집 소스별, 상태별 조회) |
| PATCH | 200 | `/api/v1/jobs/{id}/status` | 공고 상태 변경 (ACTIVE/EXPIRED 등) |

### 내부용 API (IP 화이트리스트 접근 제한)

| HTTP 메서드 | 상태코드 | 경로 | 설명 |
|---|---|---|---|
| GET | 200 | `/internal/api/v1/health` | 헬스 체크 상태 모니터링 |
| POST | 200 | `/internal/api/v1/collectors/jobs/run` | 공고 수집 파이프라인 즉시 강제 수동 작동 |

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

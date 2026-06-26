# CareerOS ERD (Entity Relationship Document)

🌐 [English](./erd.md) | **한국어**

```mermaid
erDiagram
    users {
        bigint id PK
        varchar email UK
        varchar password_hash
        varchar name
        varchar status
        varchar role
        timestamp created_at
        timestamp updated_at
    }
    resumes {
        objectId id PK
        long userId FK
        string fileName
        string storagePath
        long fileSizeBytes
        string status
        boolean active
        datetime createdAt
        datetime updatedAt
    }
    candidate_graphs {
        objectId id PK
        long userId FK
        int version
        string status
        string primaryRoleCategory
        double_array embedding
        datetime updatedAt
    }
    candidate_preferences {
        objectId id PK
        long userId FK
        string_array countries
        string_array employmentTypes
        string_array remoteTypes
        string_array roleCategories
        datetime updatedAt
    }
    github_profiles {
        objectId id PK
        long userId FK
        string username
        string encryptedToken
        boolean connectedByOAuth
        datetime connectedAt
        datetime lastSyncedAt
    }
    github_repository_analyses {
        objectId id PK
        long userId FK
        string githubRepositoryId
        string name
        string fullName
        boolean included
        string analysisStatus
        string_array skills
        string contentHash
        datetime analyzedAt
    }
    github_sync_statuses {
        objectId id PK
        long userId FK
        string status
        int analyzedCount
        int skippedCount
        int failedCount
        int excludedCount
        datetime startedAt
        datetime completedAt
        string errorMessage
    }
    jobs {
        objectId id PK
        string rawJobId FK
        string source
        string sourceJobId
        string sourceUrl
        string applyUrl
        string title
        string companyName
        string description
        string roleCategory
        string country
        string remoteType
        string employmentType
        string experienceLevel
        string status
        string lastSeenRunId
        int consecutiveMissingRuns
        double_array embedding
        datetime postedAt
        datetime createdAt
        datetime updatedAt
    }
    raw_jobs {
        objectId id PK
        string source
        string sourceJobId
        string title
        string companyName
        string description
        string country
        string remoteType
        string employmentType
        string sourceUrl
        string applyUrl
        string rawPayload
        string contentHash
        datetime postedAt
        datetime closedAt
        string normalizationStatus
        datetime createdAt
        datetime updatedAt
    }
    saved_jobs {
        objectId id PK
        long userId FK
        string jobId FK
        datetime savedAt
    }
    apply_clicks {
        objectId id PK
        long userId FK
        string jobId FK
        string applyUrl
        datetime clickedAt
    }
    job_source_configs {
        objectId id PK
        string source
        string companyName
        string boardToken
        boolean enabled
        string countryHint
    }
    collection_runs {
        objectId id PK
        string source FK
        string status
        int collectedCount
        int upsertedCount
        int failedCount
        string_array warnings
        string errorMessage
        datetime startedAt
        datetime completedAt
    }
    matches {
        objectId id PK
        long userId FK
        string jobId FK
        int candidateGraphVersion
        string status
        double score
        boolean hidden
        datetime calculatedAt
        datetime createdAt
        datetime updatedAt
    }
    advisor_reports {
        objectId id PK
        long userId FK
        string headline
        string summary
        string reportType
        string status
        string triggerReason
        datetime createdAt
        datetime updatedAt
    }
    notifications {
        objectId id PK
        long userId FK
        string type
        string message
        boolean read
        datetime createdAt
    }
    skill_taxonomy {
        string skillId PK
        string name
        string_array aliases
        string category
        string_array relatedSkills
        double marketDemand
    }
    role_taxonomy {
        string roleCategoryId PK
        string name
        string_array coreSkills
        string_array commonSkills
        string_array relatedRoles
    }
    ai_call_history {
        objectId id PK
        string useCase
        string model
        boolean success
        string failureType
        int tokensUsed
        long durationMs
        datetime calledAt
    }
    activity_logs {
        objectId id PK
        long userId FK
        string action
        string resourceType
        string resourceId
        datetime createdAt
    }
    job_digest_records {
        objectId id PK
        string jobId FK
        date digestDate
        datetime createdAt
    }
    onboarding_sessions {
        objectId id PK
        long userId FK
        string channelType
        string channelUserId
        string state
        string careerGoalText
        string resumeId FK
        string githubUsername
        string_array designatedRepos
        datetime createdAt
        datetime updatedAt
    }

    users ||--o{ resumes : "1:N (logical)"
    users ||--o| candidate_graphs : "1:1 (logical)"
    users ||--o| candidate_preferences : "1:1 (logical)"
    users ||--o| github_profiles : "1:1 (logical)"
    users ||--o{ github_repository_analyses : "1:N (logical)"
    users ||--o{ github_sync_statuses : "1:N (logical)"
    users ||--o{ matches : "1:N (logical)"
    users ||--o{ advisor_reports : "1:N (logical)"
    users ||--o{ notifications : "1:N (logical)"
    users ||--o{ saved_jobs : "1:N (logical)"
    users ||--o{ apply_clicks : "1:N (logical)"
    users ||--o| onboarding_sessions : "1:1 (logical)"
    jobs ||--o{ matches : "1:N (logical)"
    jobs ||--o{ saved_jobs : "1:N (logical)"
    jobs ||--o{ apply_clicks : "1:N (logical)"
    jobs ||--o{ job_digest_records : "1:N (logical)"
    raw_jobs ||--o{ jobs : "1:1 (logical)"
    job_source_configs ||--o{ collection_runs : "1:N (logical)"
```

## 발견 목록 요약

### PostgreSQL Tables (JPA + Flyway)

| 테이블 | 엔티티 | 비고 |
|--------|--------|------|
| `users` | `User` | 유일한 RDB 테이블 |

### MongoDB Collections

| 컬렉션 | 엔티티 | 도메인 |
|--------|--------|--------|
| `resumes` | `Resume` | resume |
| `candidate_graphs` | `CandidateGraph` | candidate |
| `candidate_preferences` | `CandidatePreference` | candidate |
| `github_profiles` | `GithubProfile` | github |
| `github_repository_analyses` | `GithubRepositoryAnalysis` | github |
| `github_sync_statuses` | `GithubSyncStatus` | github |
| `jobs` | `Job` | job |
| `raw_jobs` | `RawJob` | job |
| `saved_jobs` | `SavedJob` | job |
| `apply_clicks` | `ApplyClick` | job |
| `job_source_configs` | `JobSourceConfig` | collector |
| `collection_runs` | `CollectionRun` | collector |
| `matches` | `Match` | match |
| `advisor_reports` | `AdvisorReport` | advisor |
| `notifications` | `Notification` | notification |
| `skill_taxonomy` | `SkillTaxonomy` | taxonomy |
| `role_taxonomy` | `RoleTaxonomy` | taxonomy |
| `ai_call_history` | `AiCallHistory` | audit |
| `activity_logs` | `ActivityLog` | audit |
| `job_digest_records` | `JobDigestRecord` | digest |
| `onboarding_sessions` | `OnboardingSession` | onboarding |

> **설계 원칙**: `users` 테이블만 PostgreSQL(트랜잭션 보장 필요). 나머지는 모두 MongoDB(스키마 유연성, 임베딩 벡터, 비정형 필드).  
> 도메인 간 참조는 `userId(Long)` 또는 `jobId(String, MongoDB ObjectId)` 로 연결. Foreign Key 없음 — 느슨한 결합.

> [!IMPORTANT]
> **하이브리드 조인 제약**: PostgreSQL의 `users` 테이블과 MongoDB 컬렉션 간에는 물리적인 외래 키가 존재하지 않습니다. 도메인 간 조인(Join)이 불가능하므로, 애플리케이션 레벨에서 `userId`로 데이터를 각각 조회하여 병합하거나 비동기 이벤트 핸들러를 사용해야 합니다.

---

## PostgreSQL 스키마

### `users`

```sql
CREATE TABLE users (
    id          BIGSERIAL    PRIMARY KEY,
    email       VARCHAR(255) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    name        VARCHAR(100) NOT NULL,
    status      VARCHAR(30)  NOT NULL DEFAULT 'ACTIVE',  -- ACTIVE | DEACTIVATED
    role        VARCHAR(30)  NOT NULL DEFAULT 'USER',    -- USER | ADMIN
    created_at  TIMESTAMP    NOT NULL,
    updated_at  TIMESTAMP    NOT NULL
);

CREATE INDEX idx_users_email ON users (email);
CREATE INDEX idx_users_status_id ON users (status, id DESC); -- 커서 기반 관리자 검색
```

```mermaid
erDiagram
    USERS {
        bigserial id PK
        varchar email UK
        varchar password_hash
        varchar name
        varchar status
        varchar role
        timestamp created_at
        timestamp updated_at
    }
```

---

## MongoDB 컬렉션 스키마

### `resumes`

```
_id          ObjectId
userId       Long        @Indexed        -- users.id 참조
fileName     String
storagePath  String                      -- 파일 저장 경로 (로컬/S3)
fileSizeBytes Long
status       String                      -- UPLOADED | ANALYZING | ANALYZED | FAILED
active       Boolean
analysisResult {                         -- 임베디드 문서 (AI 분석 결과)
  extractedSkills   [{ name, confidence, evidenceText }]
  summary           String
  experienceYears   Integer
  educationLevel    String
}
createdAt    DateTime
updatedAt    DateTime

인덱스:
  userId          (@Indexed)
  {userId, active} (CompoundIndex) — setActive 쿼리 최적화
```

---

### `candidate_graphs`

```
_id                ObjectId
userId             Long        @Indexed(unique=true) — users.id 참조
version            Integer     -- 단조 증가 (rebuild 시마다 +1)
status             String      -- EMPTY | READY
skills             [{
  skillName        String
  confidence       Double      -- 0.0 ~ 1.0
  strength         String      -- STRONG | MODERATE | WEAK
  evidenceSet      [String]    -- 근거 목록
}]
projects           [{
  name             String
  skills           [String]
  description      String
}]
roleFits           [{
  roleCategory     String
  score            Double
}]
primaryRoleCategory String
embedding          [Double]    -- text-embedding-3-small, 1536 dims (Atlas Vector Search)
updatedAt          DateTime
```

---

### `candidate_preferences`

```
_id              ObjectId
userId           Long      @Indexed(unique=true)
countries        [String]
employmentTypes  [String]  -- FULL_TIME | PART_TIME | CONTRACT | INTERN
remoteTypes      [String]  -- REMOTE | HYBRID | ONSITE
roleCategories   [String]
updatedAt        DateTime
```

---

### `github_profiles`

```
_id              ObjectId
userId           Long      @Indexed(unique=true)
username         String    -- GitHub username
encryptedToken   String    -- AES-256-GCM 암호화된 OAuth token (null = public 모드)
connectedByOAuth Boolean
connectedAt      DateTime
lastSyncedAt     DateTime
```

---

### `github_repository_analyses`

```
_id                  ObjectId
userId               Long      @Indexed
githubRepositoryId   String    -- GitHub repo node ID
name                 String
fullName             String    -- owner/repo
included             Boolean   -- 사용자 포함/제외 설정
analysisStatus       String    -- PENDING | ANALYZED | SKIPPED | FAILED
skills               [String]  -- 추출된 스킬 목록
contentHash          String    -- SHA-256, 변경 감지용
analyzedAt           DateTime

인덱스:
  userId                              (@Indexed)
  {userId, githubRepositoryId}        (CompoundIndex, unique=true)
```

---

### `github_sync_statuses`

```
_id            ObjectId (UUID 형태)
userId         Long      @Indexed
status         String    -- QUEUED | IN_PROGRESS | COMPLETED | FAILED
analyzedCount  Integer
skippedCount   Integer
failedCount    Integer
excludedCount  Integer
startedAt      DateTime
completedAt    DateTime
errorMessage   String
```

---

### `jobs`

```
_id                    ObjectId
rawJobId               String      -- raw_jobs._id 참조
source                 String      -- GREENHOUSE | LEVER | ASHBY | SARAMIN | WANTED | REMOTEOK | MANUAL
sourceJobId            String      -- 소스 내 고유 ID
sourceUrl              String
applyUrl               String
title                  String
companyName            String
description            String
roleCategory           String      -- BACKEND_ENGINEER | FRONTEND_ENGINEER | ...
country                String      @Indexed
remoteType             String      -- REMOTE | HYBRID | ONSITE | UNKNOWN
employmentType         String      -- FULL_TIME | PART_TIME | CONTRACT | INTERN | UNKNOWN
experienceLevel        String      -- JUNIOR | MID | SENIOR | UNKNOWN
requiredSkills         [{
  name                 String
  evidenceText         String
}]
preferredSkills        [{
  name                 String
  evidenceText         String
}]
status                 String      @Indexed    -- ACTIVE | EXPIRED | NEEDS_REVIEW
lastSeenRunId          String
consecutiveMissingRuns Integer     -- 연속 미출현 횟수 (만료 감지)
embedding              [Double]    -- text-embedding-3-small, 1536 dims
postedAt               DateTime
createdAt              DateTime
updatedAt              DateTime

인덱스:
  {source, sourceJobId}  (CompoundIndex, unique=true)
  country                (@Indexed)
  status                 (@Indexed)
```

---

### `raw_jobs`

```
_id                    ObjectId
source                 String
sourceJobId            String
title                  String
companyName            String
description            String
country                String
remoteType             String      -- 정규화 전 원문 값
employmentType         String      -- 정규화 전 원문 값
sourceUrl              String
applyUrl               String
rawPayload             String      -- 원문 JSON 전체 보존
contentHash            String      -- SHA-256(title + description)
postedAt               DateTime
closedAt               DateTime
normalizationStatus    String      -- PENDING | IN_PROGRESS | NORMALIZED | FAILED | NEEDS_REVIEW
createdAt              DateTime
updatedAt              DateTime

인덱스:
  {source, sourceJobId}  (CompoundIndex, unique=true)
```

---

### `saved_jobs`

```
_id      ObjectId
userId   Long
jobId    String    -- jobs._id 참조
savedAt  DateTime

인덱스:
  {userId, jobId}   (CompoundIndex, unique=true)
  {userId, savedAt} (CompoundIndex, DESC) — 커서 페이지네이션
```

---

### `apply_clicks`

```
_id        ObjectId
userId     Long
jobId      String    -- jobs._id 참조
applyUrl   String
clickedAt  DateTime

인덱스:
  {userId, jobId}  (CompoundIndex)
```

---

### `job_source_configs`

```
_id          ObjectId
source       String    -- JobSource enum
companyName  String
boardToken   String    -- 소스별 인증 토큰 / company slug
enabled      Boolean   @Indexed
countryHint  String

인덱스:
  {source, boardToken}  (CompoundIndex, unique=true)
  enabled               (@Indexed)
```

---

### `collection_runs`

```
_id             ObjectId
source          String      @Indexed
status          String      -- RUNNING | COMPLETED | PARTIAL_SUCCESS | FAILED
collectedCount  Integer
upsertedCount   Integer
failedCount     Integer
warnings        [String]
errorMessage    String
startedAt       DateTime
completedAt     DateTime

인덱스:
  source                        (@Indexed)
  {source, startedAt}           (CompoundIndex, DESC) — 이력 조회
```

---

### `matches`

```
_id                    ObjectId
userId                 Long        @Indexed
jobId                  String      @Indexed    -- jobs._id 참조
candidateGraphVersion  Integer     -- 계산 시점의 CandidateGraph.version
status                 String      -- PENDING | CALCULATED | STRONG_MATCH | STALE | FAILED
score                  Double      -- 0 ~ 100
hidden                 Boolean
scoreBreakdown {                   -- 임베디드 문서
  skillMatch           Double      -- 45%
  evidenceMatch        Double      -- 25%
  roleFit              Double      -- 15%
  preferenceFit        Double      -- 10%
  freshness            Double      -- 5%
  total                Double
}
explanation {                      -- 임베디드 문서
  summary              String
  highlights           [String]
  missingSkills        [String]
}
calculatedAt           DateTime
createdAt              DateTime
updatedAt              DateTime

인덱스:
  userId                      (@Indexed)
  jobId                       (@Indexed)
  {userId, jobId}             (CompoundIndex, unique=true)
  {userId, score}             (CompoundIndex, DESC) — top match 정렬
```

---

### `advisor_reports`

```
_id              ObjectId
userId           Long        @Indexed
headline         String
summary          String
recommendedJobs  [{
  jobId          String
  title          String
  companyName    String
  score          Double
  narrative      String
}]
applyNowList     [same as recommendedJobs]
missingSkills    [{
  skillName      String
  priority       String
  reason         String
}]
nextActions      [{
  type           String
  description    String
  priority       String
}]
reportType       String      -- AI | RULE_BASED
status           String      -- GENERATING | READY | FAILED
triggerReason    String
createdAt        DateTime
updatedAt        DateTime

인덱스:
  userId                      (@Indexed)
  {userId, createdAt}         (CompoundIndex, DESC)
```

---

### `notifications`

```
_id       ObjectId
userId    Long      @Indexed
type      String    -- STRONG_MATCH_FOUND | RESUME_ANALYSIS_FAILED | GITHUB_SYNC_FAILED |
                    --  WEEKLY_REPORT_READY | NEW_APPLY_NOW_RECOMMENDATION | ADVISOR_REPORT_READY
message   String
metadata  { String -> String }   -- jobId, reportId 등 컨텍스트
read      Boolean
createdAt DateTime

인덱스:
  userId                       (@Indexed)
  {userId, read, _id}          (CompoundIndex, DESC) — 미읽음 우선 정렬
```

---

### `skill_taxonomy`

```
_id (skillId)    String      -- e.g. "skill_spring_boot"
name             String      -- e.g. "Spring Boot"
aliases          [String]    @Indexed   -- 대소문자 무관 매핑용
category         String      -- LANGUAGE | BACKEND_FRAMEWORK | DATABASE | INFRA | FRONTEND | DATA | ML
relatedSkills    [String]    -- 다른 skillId 목록
marketDemand     Double      -- 0.0 ~ 1.0
```

---

### `role_taxonomy`

```
_id (roleCategoryId)  String    -- e.g. "BACKEND_ENGINEER"
name                  String
coreSkills            [String]  -- skillId 목록
commonSkills          [String]  -- skillId 목록
relatedRoles          [String]  -- roleCategoryId 목록
```

---

### `ai_call_history`

```
_id          ObjectId
useCase      String     -- RESUME_ANALYSIS | JOB_NORMALIZATION | ADVISOR_REPORT | ...
model        String     -- gpt-4o | gpt-4o-mini
success      Boolean
failureType  String     -- TIMEOUT | RATE_LIMIT | INVALID_JSON | ... (null if success)
tokensUsed   Integer
durationMs   Long
calledAt     DateTime   @Indexed

인덱스:
  calledAt              (@Indexed)
  {useCase, success}    (CompoundIndex) — 통계 집계
```

---

### `activity_logs`

```
_id           ObjectId
userId        Long      @Indexed
action        String    -- RESUME_UPLOADED | RESUME_ANALYZED | GITHUB_SYNCED | MATCH_CALCULATED | ...
resourceType  String    -- RESUME | GITHUB_SYNC | JOB | MATCH
resourceId    String
createdAt     DateTime  @Indexed(expireAfterSeconds=7776000)  -- TTL 90일 자동 삭제
```

---

### `job_digest_records`

```
_id         ObjectId
jobId       String      -- jobs._id 참조
digestDate  LocalDate
createdAt   DateTime

인덱스:
  {jobId, digestDate}   (CompoundIndex, unique=true) — 중복 발송 방지
```

---

### `onboarding_sessions`

```
_id               ObjectId
userId            Long      @Indexed
channelType       String    -- DISCORD | TELEGRAM
channelUserId     String    -- Discord/Telegram 사용자 ID
state             String    -- CAREER_GOAL | RESUME | GITHUB | COMPLETE | FAILED
careerGoalText    String
resumeId          String    -- resumes._id 참조
githubUsername    String
designatedRepos   [String]
createdAt         DateTime
updatedAt         DateTime

인덱스:
  userId                           (@Indexed)
  {channelType, channelUserId}     (CompoundIndex, unique=true) — 채널 기반 세션 조회
```

---

## 도메인 간 참조 관계 요약

| From | To | Key | 방향 |
|------|----|-----|------|
| resumes | users | `userId` (Long) | N:1 |
| candidate_graphs | users | `userId` (Long) | 1:1 |
| candidate_preferences | users | `userId` (Long) | 1:1 |
| github_profiles | users | `userId` (Long) | 1:1 |
| github_repository_analyses | users | `userId` (Long) | N:1 |
| github_sync_statuses | users | `userId` (Long) | N:1 |
| matches | users | `userId` (Long) | N:1 |
| matches | jobs | `jobId` (String) | N:1 |
| saved_jobs | users | `userId` (Long) | N:1 |
| saved_jobs | jobs | `jobId` (String) | N:1 |
| apply_clicks | users | `userId` (Long) | N:1 |
| apply_clicks | jobs | `jobId` (String) | N:1 |
| jobs | raw_jobs | `rawJobId` (String) | 1:1 |
| advisor_reports | users | `userId` (Long) | N:1 |
| notifications | users | `userId` (Long) | N:1 |
| activity_logs | users | `userId` (Long) | N:1 |
| job_digest_records | jobs | `jobId` (String) | N:1 |
| onboarding_sessions | users | `userId` (Long) | 1:1 |
| collection_runs | job_source_configs | `source` (논리) | N:1 |

> 모든 참조는 애플리케이션 레벨 참조 (DB FK 없음). `userId`는 `users.id` (PostgreSQL Long), `jobId`는 MongoDB ObjectId String.

---

## Redis 키 구조 (캐시 / 큐 / 락)

| 키 패턴 | 용도 | TTL |
|---------|------|-----|
| `access:{userId}` | JWT 액세스 토큰 | 1h |
| `refresh:{token}` | JWT 리프레시 토큰 | 7d |
| `match:user:{userId}:top` | 상위 매칭 캐시 | 30m |
| `advisor:user:{userId}:dashboard` | 어드바이저 대시보드 캐시 | 1h |
| `aiCallStats` | AI 호출 통계 집계 캐시 | CacheManager TTL |
| `taxonomy:skills` | 스킬 택소노미 캐시 | CacheManager TTL |
| `taxonomy:roles` | 역할 택소노미 캐시 | CacheManager TTL |
| `lock:rebuild:{userId}` | CandidateGraph rebuild 분산 락 | 60s |
| `lock:resume-analysis:{userId}:{resumeId}` | 이력서 분석 분산 락 | 30s |
| `lock:resume-active:{userId}` | 활성 이력서 변경 분산 락 | 10s |
| `lock:match:{userId}:{jobId}` | 매칭 재계산 분산 락 | 10s |
| `lock:collector:{source}` | 수집기 중복 실행 방지 락 | 수집 시간 |
| `queue:resume-analysis` | 이력서 분석 작업 큐 | — |
| `queue:github-sync` | GitHub 동기화 작업 큐 | — |
| `queue:job-normalization` | 공고 정규화 작업 큐 | — |
| `queue:match-recalculation` | 매칭 재계산 작업 큐 | — |
| `queue:advisor-report` | 어드바이저 리포트 생성 큐 | — |

> [!WARNING]
> **분산 락 타임아웃 구성**: Redis 분산 락(예: `lock:rebuild:{userId}`)은 데드락 방지를 위해 임계 타임아웃(TTL)이 자동 부여됩니다. 락을 획득하고 처리하는 비즈니스 작업은 반드시 락 임계 시간 이내에 완료되어야 하며, 이를 초과할 경우 데이터 정합성이 깨질 수 있으므로 작업 분량을 적절히 제어해야 합니다.

---

[◀ 이전 (시스템 아키텍처 개요)](../architecture/system-overview.ko.md) | [메인 인덱스](../../README.ko.md) | [다음 (아키텍처 의사결정 이력) ▶](../../adr/ADR-001-postgresql-mongodb-hybrid.ko.md)

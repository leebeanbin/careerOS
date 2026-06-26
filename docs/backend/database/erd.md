# CareerOS ERD (Entity Relationship Document)

🌐 **English** | [한국어](./erd.ko.md)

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

## Entity Catalog Summary

### PostgreSQL Tables (JPA + Flyway)

| Table | Entity | Notes |
|--------|--------|------|
| `users` | `User` | Only RDB table |

### MongoDB Collections

| Collection | Entity | Domain |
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

> **Design Principles**: Only the `users` table resides in PostgreSQL (requires transaction guarantees). All other records reside in MongoDB (schema flexibility, embedding vectors, unstructured payload fields).  
> Cross-domain references are linked via `userId` (Long) or `jobId` (String representation of MongoDB ObjectId). No foreign keys exist at the database level — enforced at the application level for loose coupling.

> [!IMPORTANT]
> **Hybrid Query & Join Constraints**: Because PostgreSQL tables and MongoDB collections have no physical database-level foreign key constraints, you cannot run standard database JOIN queries across them. Instead, query data by `userId` in parallel at the application level or use asynchronous event handlers.

---

## PostgreSQL Schema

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
CREATE INDEX idx_users_status_id ON users (status, id DESC); -- Cursor-based admin search optimization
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

## MongoDB Collection Schema

### `resumes`

```
_id          ObjectId
userId       Long        @Indexed        -- references users.id
fileName     String
storagePath  String                      -- File storage path (local / S3)
fileSizeBytes Long
status       String                      -- UPLOADED | ANALYZING | ANALYZED | FAILED
active       Boolean
analysisResult {                         -- Embedded document (AI analysis result)
  extractedSkills   [{ name, confidence, evidenceText }]
  summary           String
  experienceYears   Integer
  educationLevel    String
}
createdAt    DateTime
updatedAt    DateTime

Indexes:
  userId          (@Indexed)
  {userId, active} (CompoundIndex) — setActive query optimization
```

---

### `candidate_graphs`

```
_id                ObjectId
userId             Long        @Indexed(unique=true) — references users.id
version            Integer     -- Monotonically increasing (+1 per rebuild)
status             String      -- EMPTY | READY
skills             [{
  skillName        String
  confidence       Double      -- 0.0 ~ 1.0
  strength         String      -- STRONG | MODERATE | WEAK
  evidenceSet      [String]    -- Evidence set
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
encryptedToken   String    -- AES-256-GCM encrypted OAuth token (null if public mode)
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
included             Boolean   -- User inclusion / exclusion flag
analysisStatus       String    -- PENDING | ANALYZED | SKIPPED | FAILED
skills               [String]  -- Extracted skills list
contentHash          String    -- SHA-256, for change detection
analyzedAt           DateTime

Indexes:
  userId                              (@Indexed)
  {userId, githubRepositoryId}        (CompoundIndex, unique=true)
```

---

### `github_sync_statuses`

```
_id            ObjectId (UUID string representation)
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
rawJobId               String      -- references raw_jobs._id
source                 String      -- GREENHOUSE | LEVER | ASHBY | SARAMIN | WANTED | REMOTEOK | MANUAL
sourceJobId            String      -- Unique ID in source feed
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
consecutiveMissingRuns Integer     -- Consecutive runs missing (for expiry detection)
embedding              [Double]    -- text-embedding-3-small, 1536 dims
postedAt               DateTime
createdAt              DateTime
updatedAt              DateTime

Indexes:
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
remoteType             String      -- Original raw value before normalization
employmentType         String      -- Original raw value before normalization
sourceUrl              String
applyUrl               String
rawPayload             String      -- Entire raw JSON payload preserved
contentHash            String      -- SHA-256(title + description)
postedAt               DateTime
closedAt               DateTime
normalizationStatus    String      -- PENDING | IN_PROGRESS | NORMALIZED | FAILED | NEEDS_REVIEW
createdAt              DateTime
updatedAt              DateTime

Indexes:
  {source, sourceJobId}  (CompoundIndex, unique=true)
```

---

### `saved_jobs`

```
_id      ObjectId
userId   Long
jobId    String    -- references jobs._id
savedAt  DateTime

Indexes:
  {userId, jobId}   (CompoundIndex, unique=true)
  {userId, savedAt} (CompoundIndex, DESC) — Cursor pagination optimization
```

---

### `apply_clicks`

```
_id        ObjectId
userId     Long
jobId      String    -- references jobs._id
applyUrl   String
clickedAt  DateTime

Indexes:
  {userId, jobId}  (CompoundIndex)
```

---

### `job_source_configs`

```
_id          ObjectId
source       String    -- JobSource enum
companyName  String
boardToken   String    -- Auth token or company slug per source
enabled      Boolean   @Indexed
countryHint  String

Indexes:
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

Indexes:
  source                        (@Indexed)
  {source, startedAt}           (CompoundIndex, DESC) — Run history lookup
```

---

### `matches`

```
_id                    ObjectId
userId                 Long        @Indexed
jobId                  String      @Indexed    -- references jobs._id
candidateGraphVersion  Integer     -- CandidateGraph.version at calculation time
status                 String      -- PENDING | CALCULATED | STRONG_MATCH | STALE | FAILED
score                  Double      -- 0 ~ 100
hidden                 Boolean
scoreBreakdown {                   -- Embedded document
  skillMatch           Double      -- 45%
  evidenceMatch        Double      -- 25%
  roleFit              Double      -- 15%
  preferenceFit        Double      -- 10%
  freshness            Double      -- 5%
  total                Double
}
explanation {                      -- Embedded document
  summary              String
  highlights           [String]
  missingSkills        [String]
}
calculatedAt           DateTime
createdAt              DateTime
updatedAt              DateTime

Indexes:
  userId                      (@Indexed)
  jobId                       (@Indexed)
  {userId, jobId}             (CompoundIndex, unique=true)
  {userId, score}             (CompoundIndex, DESC) — top match sorting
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

Indexes:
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
metadata  { String -> String }   -- jobId, reportId context data
read      Boolean
createdAt DateTime

Indexes:
  userId                       (@Indexed)
  {userId, read, _id}          (CompoundIndex, DESC) — Unread first sorting
```

---

### `skill_taxonomy`

```
_id (skillId)    String      -- e.g. "skill_spring_boot"
name             String      -- e.g. "Spring Boot"
aliases          [String]    @Indexed   -- For case-insensitive mapping
category         String      -- LANGUAGE | BACKEND_FRAMEWORK | DATABASE | INFRA | FRONTEND | DATA | ML
relatedSkills    [String]    -- List of other skillIds
marketDemand     Double      -- 0.0 ~ 1.0
```

---

### `role_taxonomy`

```
_id (roleCategoryId)  String    -- e.g. "BACKEND_ENGINEER"
name                  String
coreSkills            [String]  -- List of skillIds
commonSkills          [String]  -- List of skillIds
relatedRoles          [String]  -- List of roleCategoryIds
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

Indexes:
  calledAt              (@Indexed)
  {useCase, success}    (CompoundIndex) — Stats aggregation
```

---

### `activity_logs`

```
_id           ObjectId
userId        Long      @Indexed
action        String    -- RESUME_UPLOADED | RESUME_ANALYZED | GITHUB_SYNCED | MATCH_CALCULATED | ...
resourceType  String    -- RESUME | GITHUB_SYNC | JOB | MATCH
resourceId    String
createdAt     DateTime  @Indexed(expireAfterSeconds=7776000)  -- TTL 90 days automatic deletion
```

---

### `job_digest_records`

```
_id         ObjectId
jobId       String      -- references jobs._id
digestDate  LocalDate
createdAt   DateTime

Indexes:
  {jobId, digestDate}   (CompoundIndex, unique=true) — Prevent duplicate delivery
```

---

### `onboarding_sessions`

```
_id               ObjectId
userId            Long      @Indexed
channelType       String    -- DISCORD | TELEGRAM
channelUserId     String    -- Discord/Telegram user ID
state             String    -- CAREER_GOAL | RESUME | GITHUB | COMPLETE | FAILED
careerGoalText    String
resumeId          String    -- references resumes._id
githubUsername    String
designatedRepos   [String]
createdAt         DateTime
updatedAt         DateTime

Indexes:
  userId                           (@Indexed)
  {channelType, channelUserId}     (CompoundIndex, unique=true) — Channel-based session lookup
```

---

## Cross-Domain Reference Summary

| From | To | Key | Cardinality |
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
| collection_runs | job_source_configs | `source` (logical) | N:1 |

> All references are enforced at the application level (no DB foreign keys). `userId` refers to `users.id` (PostgreSQL Long), and `jobId` refers to `jobs._id` (MongoDB ObjectId string).

---

## Redis Key Structure (Cache / Queue / Lock)

| Key Pattern | Purpose | TTL |
|---------|------|-----|
| `access:{userId}` | JWT Access Token cached value | 1h |
| `refresh:{token}` | JWT Refresh Token session key | 7d |
| `match:user:{userId}:top` | Top matching jobs cache | 30m |
| `advisor:user:{userId}:dashboard` | Advisor dashboard analytics cache | 1h |
| `aiCallStats` | AI provider invocation counts cache | CacheManager TTL |
| `taxonomy:skills` | Skill taxonomy dictionary cache | CacheManager TTL |
| `taxonomy:roles` | Role taxonomy category cache | CacheManager TTL |
| `lock:rebuild:{userId}` | CandidateGraph build concurrency distributed lock | 60s |
| `lock:resume-analysis:{userId}:{resumeId}` | Resume AI parsing transaction distributed lock | 30s |
| `lock:resume-active:{userId}` | Primary active resume updates distributed lock | 10s |
| `lock:match:{userId}:{jobId}` | Match score calculation distributed lock | 10s |
| `lock:collector:{source}` | Prevent duplicate scraper executor instances lock | Scrape duration |
| `queue:resume-analysis` | Resume analysis job queue | — |
| `queue:github-sync` | GitHub sync work queue | — |
| `queue:job-normalization` | Job normalization task queue | — |
| `queue:match-recalculation` | Match recalculation work queue | — |
| `queue:advisor-report` | Advisor report generation request queue | — |

> [!WARNING]
> **Distributed Lock Lease Time Constraints**: Every Redis distributed lock (e.g. `lock:rebuild:{userId}`) has an automatic lease expiration time (TTL) to prevent deadlocks. Long-running transactions or operations must complete well within this window. Exceeding this lease duration will release the lock early, resulting in concurrent thread execution and database integrity failures.

---

[◀ Previous (System Overview)](../architecture/system-overview.md) | [Main Index](../../README.md) | [Next (Architecture Decision Records) ▶](../../adr/ADR-001-postgresql-mongodb-hybrid.md)

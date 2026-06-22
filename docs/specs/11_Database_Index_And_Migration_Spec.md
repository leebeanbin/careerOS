# CareerOS Database, Index, and Migration Specification v1.0

CareerOS uses PostgreSQL, MongoDB, and Redis.

## 1. PostgreSQL Tables

### users

```sql
create table users (
    id bigserial primary key,
    email varchar(255) not null unique,
    password_hash varchar(255) not null,
    name varchar(100) not null,
    status varchar(30) not null default 'ACTIVE',
    created_at timestamp not null,
    updated_at timestamp not null
);
```

> NOTE: GitHub OAuth tokens are stored in MongoDB (`github_profiles` collection with AES-256 encrypted token field), not in PostgreSQL. See §2 `github_profiles` for the document schema.
> The `github_oauth_tokens` PostgreSQL table from earlier drafts is **removed**; all GitHub credential data lives in MongoDB to avoid cross-database join complexity.

## 2. MongoDB Collections

### resumes

Document:

```json
{
  "_id": "resume_001",
  "userId": 1,
  "fileName": "resume.pdf",
  "fileKey": "resumes/1/20260617-a1b2c3d4.pdf",
  "fileSizeBytes": 524288,
  "status": "ANALYZED",
  "active": false,
  "textExtractionStatus": "SUCCESS",
  "analysisStatus": "SUCCESS",
  "analysisResult": {},
  "createdAt": "2026-06-17T13:00:00",
  "updatedAt": "2026-06-17T13:00:00"
}
```

Indexes:

```javascript
db.resumes.createIndex({ userId: 1, createdAt: -1 })
db.resumes.createIndex({ userId: 1, status: 1 })
```

### candidate_graphs

Document:

```json
{
  "_id": "graph_003",
  "userId": 1,
  "version": 3,
  "active": true,
  "status": "READY",
  "skills": [
    {
      "skillId": "skill_spring_boot",
      "name": "Spring Boot",
      "domain": "Backend",
      "category": "Framework",
      "confidence": 0.94,
      "evidenceStrength": "STRONG",
      "evidenceCount": 7,
      "sources": ["RESUME", "GITHUB"],
      "lastSeenAt": "2026-06-17T13:00:00+09:00"
    }
  ],
  "projects": [],
  "preferences": {},
  "embedding": [],
  "createdAt": "2026-06-17T13:00:00",
  "updatedAt": "2026-06-17T13:00:00"
}
```

Indexes:

```javascript
db.candidate_graphs.createIndex({ userId: 1, version: -1 })
db.candidate_graphs.createIndex({ userId: 1, active: 1 })
db.candidate_graphs.createIndex({ "skills.skillId": 1 })
```

Vector index (path = top-level `embedding` field on document, NOT nested):

```javascript
{
  "fields": [
    {
      "type": "vector",
      "path": "embedding",
      "numDimensions": 1536,
      "similarity": "cosine"
    }
  ]
}
```

### github_profiles

Document:

```json
{
  "_id": "github_profile_001",
  "userId": 1,
  "username": "octocat",
  "encryptedToken": "AES256_ENCRYPTED_VALUE_OR_NULL",
  "connectedByOAuth": true,
  "connectedAt": "2026-06-17T13:00:00",
  "updatedAt": "2026-06-17T13:00:00"
}
```

> `encryptedToken` is `null` when `connectedByOAuth = false` (public username mode). AES-256 key is provided via `GITHUB_TOKEN_ENC_KEY` environment variable.

```javascript
db.github_profiles.createIndex({ userId: 1 }, { unique: true })
db.github_profiles.createIndex({ username: 1 })
```

### github_repository_analyses

```javascript
db.github_repository_analyses.createIndex({ userId: 1, githubRepoId: 1 }, { unique: true })
db.github_repository_analyses.createIndex({ userId: 1, lastAnalyzedAt: -1 })
db.github_repository_analyses.createIndex({ userId: 1, included: 1 })
db.github_repository_analyses.createIndex({ analysisHash: 1 })
```

### github_sync_statuses

Document:

```json
{
  "_id": "github_sync_001",
  "userId": 1,
  "status": "COMPLETED",
  "startedAt": "2026-06-17T13:00:00",
  "completedAt": "2026-06-17T13:02:30",
  "analyzedCount": 12,
  "skippedCount": 3,
  "failedCount": 0,
  "excludedCount": 1,
  "errorMessage": null
}
```

> This collection backs `GET /api/v1/github/sync/{syncId}` (US-011). The `syncId` returned by `POST /api/v1/github/sync` is the `_id` of this document.

```javascript
db.github_sync_statuses.createIndex({ userId: 1, startedAt: -1 })
db.github_sync_statuses.createIndex({ status: 1, startedAt: -1 })
```

### raw_jobs

```javascript
db.raw_jobs.createIndex({ source: 1, sourceJobId: 1 }, { unique: true })
db.raw_jobs.createIndex({ source: 1, collectedAt: -1 })
db.raw_jobs.createIndex({ contentHash: 1 })
```

### jobs

```javascript
db.jobs.createIndex({ source: 1, sourceJobId: 1 }, { unique: true })
db.jobs.createIndex({ status: 1, postedAt: -1 })
db.jobs.createIndex({ country: 1, roleCategory: 1, employmentType: 1 })
db.jobs.createIndex({ remoteType: 1 })
db.jobs.createIndex({ experienceLevel: 1 })
db.jobs.createIndex({ "requiredSkills.skillId": 1 })
db.jobs.createIndex({ "preferredSkills.skillId": 1 })
```

Atlas Search index fields:

```json
{
  "mappings": {
    "dynamic": false,
    "fields": {
      "title": { "type": "string" },
      "description": { "type": "string" },
      "company.name": { "type": "string" },
      "requiredSkills.name": { "type": "string" },
      "preferredSkills.name": { "type": "string" }
    }
  }
}
```

Vector index:

```javascript
{
  "fields": [
    {
      "type": "vector",
      "path": "embedding",
      "numDimensions": 1536,
      "similarity": "cosine"
    }
  ]
}
```

### matches

Document:

```json
{
  "_id": "match_001",
  "userId": 1,
  "jobId": "job_001",
  "candidateGraphId": "graph_003",
  "candidateGraphVersion": 3,
  "jobContentHash": "sha256_abc",
  "status": "STRONG_MATCH",
  "score": 87,
  "scoreBreakdown": {
    "skill": 0.82,
    "evidence": 0.76,
    "role": 0.9,
    "preference": 0.95,
    "freshness": 0.8
  },
  "matchedSkills": [],
  "missingSkills": [],
  "evidence": [],
  "explanation": "string",
  "calculatorVersion": "v1",
  "calculatedAt": "2026-06-17T13:00:00",
  "createdAt": "2026-06-17T13:00:00",
  "updatedAt": "2026-06-17T13:00:00"
}
```

```javascript
db.matches.createIndex({ userId: 1, jobId: 1 }, { unique: true })
db.matches.createIndex({ userId: 1, score: -1 })
db.matches.createIndex({ userId: 1, status: 1, score: -1 })
db.matches.createIndex({ jobId: 1 })
db.matches.createIndex({ candidateGraphId: 1 })
```

### advisor_reports

Document:

```json
{
  "_id": "advisor_report_001",
  "userId": 1,
  "candidateGraphId": "graph_003",
  "candidateGraphVersion": 3,
  "jobSnapshotAt": "2026-06-17T13:00:00",
  "status": "COMPLETED",
  "summary": "string",
  "newJobsFound": 42,
  "strongMatches": 7,
  "applyNow": 3,
  "skillGaps": [],
  "nextActions": [],
  "marketInsights": [],
  "topRecommendations": [],
  "generatedAt": "2026-06-17T13:00:00",
  "createdAt": "2026-06-17T13:00:00"
}
```

```javascript
db.advisor_reports.createIndex({ userId: 1, generatedAt: -1 })
db.advisor_reports.createIndex({ userId: 1, status: 1 })
db.advisor_reports.createIndex({ candidateGraphId: 1 })
```

### saved_jobs

```javascript
db.saved_jobs.createIndex({ userId: 1, jobId: 1 }, { unique: true })
db.saved_jobs.createIndex({ userId: 1, savedAt: -1 })
```

### apply_clicks

```javascript
db.apply_clicks.createIndex({ userId: 1, jobId: 1 })
db.apply_clicks.createIndex({ userId: 1, clickedAt: -1 })
db.apply_clicks.createIndex({ jobId: 1, clickedAt: -1 })
```

### candidates

```javascript
db.candidates.createIndex({ userId: 1 }, { unique: true })
```

### skill_taxonomy

```javascript
db.skill_taxonomy.createIndex({ canonicalName: 1 }, { unique: true })
db.skill_taxonomy.createIndex({ aliases: 1 })
db.skill_taxonomy.createIndex({ category: 1 })
```

### role_taxonomy

```javascript
db.role_taxonomy.createIndex({ roleCategory: 1 }, { unique: true })
db.role_taxonomy.createIndex({ aliases: 1 })
```

### notifications

Document:

```json
{
  "_id": "notif_001",
  "userId": 1,
  "type": "STRONG_MATCH_FOUND",
  "message": "Backend Engineer 포지션에 강한 매칭이 발견되었습니다.",
  "metadata": { "jobId": "job_001" },
  "read": false,
  "createdAt": "2026-06-17T13:00:00"
}
```

Indexes:

```javascript
db.notifications.createIndex({ userId: 1, createdAt: -1 })
db.notifications.createIndex({ userId: 1, read: 1, createdAt: -1 })
```

### candidate_preferences

Document:

```json
{
  "_id": "pref_001",
  "userId": 1,
  "countries": ["KR", "US"],
  "employmentTypes": ["FULL_TIME", "INTERNSHIP"],
  "remoteTypes": ["REMOTE", "HYBRID"],
  "roleCategories": ["BACKEND_ENGINEER"],
  "experienceLevels": [],
  "updatedAt": "2026-06-17T13:00:00"
}
```

> NOTE: `experienceLevels` is stored on the entity but is NOT exposed via `PATCH /api/v1/candidates/me/preferences` in MVP — it always defaults to `[]` (all experience levels accepted). The DTO (`CandidateDto.PreferenceRequest/Response`) omits this field intentionally.

Indexes:

```javascript
db.candidate_preferences.createIndex({ userId: 1 }, { unique: true })
```

### ai_call_histories

Document:

```json
{
  "_id": "ai_call_001",
  "traceId": "trace_abc",
  "userId": 1,
  "useCase": "RESUME_EXTRACTION",
  "model": "gpt-4o-mini",
  "inputTokens": 1200,
  "outputTokens": 400,
  "durationMs": 2300,
  "result": "SUCCESS",
  "failureType": null,
  "createdAt": "2026-06-17T13:00:00"
}
```

Indexes:

```javascript
db.ai_call_histories.createIndex({ userId: 1, createdAt: -1 })
db.ai_call_histories.createIndex({ useCase: 1, result: 1, createdAt: -1 })
db.ai_call_histories.createIndex({ createdAt: -1 })
```

### job_collection_histories

Document:

```json
{
  "_id": "jch_001",
  "source": "GREENHOUSE",
  "jobId": "job_001",
  "action": "CREATED",
  "runId": "run_001",
  "createdAt": "2026-06-17T13:00:00"
}
```

Indexes:

```javascript
db.job_collection_histories.createIndex({ source: 1, jobId: 1 })
db.job_collection_histories.createIndex({ runId: 1 })
```

### collection_runs

Document:

```json
{
  "_id": "run_001",
  "source": "GREENHOUSE",
  "status": "SUCCESS",
  "startedAt": "2026-06-17T13:00:00+09:00",
  "finishedAt": "2026-06-17T13:05:00+09:00",
  "collectedCount": 120,
  "createdCount": 12,
  "updatedCount": 8,
  "skippedCount": 100,
  "failedCount": 0,
  "errorMessage": null
}
```

Indexes:

```javascript
db.collection_runs.createIndex({ source: 1, startedAt: -1 })
db.collection_runs.createIndex({ status: 1, startedAt: -1 })
```

### activity_logs

```javascript
db.activity_logs.createIndex({ userId: 1, createdAt: -1 })
db.activity_logs.createIndex({ eventType: 1, createdAt: -1 })
```

## 3. Redis Keys

### Locks

```text
lock:resume-analysis:{userId}:{resumeId}     — prevent concurrent analysis of same resume
lock:github-sync:{userId}                    — prevent concurrent sync for same user
lock:collector:{source}                      — prevent concurrent collection for same source
lock:match-recalculation:{userId}            — prevent concurrent recalculation for same user
lock:advisor-report:{userId}                 — prevent concurrent report generation
```

All locks use `setIfAbsent` with UUID guard value (see spec 16 §4 DistributedLockAspect).
Default leaseTime: 30s for analysis/sync, 5m for match-recalculation.

### Queues

```text
queue:resume-analysis        — LPUSH by event listener, RPOP by ResumeAnalysisWorker
queue:github-sync            — LPUSH by GithubService.sync(), RPOP by GithubSyncWorker
queue:job-normalization      — LPUSH by JobEventListener, RPOP by JobNormalizationWorker
queue:match-recalculation    — LPUSH by MatchEventListener, RPOP by MatchRecalculationWorker
queue:advisor-report         — LPUSH by AdvisorEventListener, RPOP by AdvisorReportWorker
```

### Cache

```text
advisor:user:{userId}:dashboard          TTL 1h
match:user:{userId}:top                  TTL 30m
job:detail:{jobId}                       TTL 6h
market:stats:{roleCategory}:{country}    TTL 24h
```

### Auth Whitelist

```text
auth:access:{userId}          — access token value stored for whitelist check  TTL = token expiry (1h)
auth:refresh:{userId}         — refresh token value stored for rotation         TTL = token expiry (7d)
```

Key schema rule: `{domain}:user:{userId}:{scope}` or `{domain}:{entityType}:{id}:{scope}`.
All cache repositories must define TTL as a constant.

## 4. Migration Order

1. PostgreSQL `users` table.
2. MongoDB collections and indexes (all at once — no cross-collection FK):
   ```text
   resumes, candidate_graphs, candidate_preferences
   github_profiles, github_repository_analyses, github_sync_statuses
   raw_jobs, jobs
   matches
   advisor_reports
   saved_jobs, apply_clicks
   notifications
   skill_taxonomy, role_taxonomy
   ai_call_histories, job_collection_histories, collection_runs, activity_logs
   ```
3. Atlas Search indexes (MongoDB Atlas UI or CLI — `jobs` collection `title`, `description`, `skills`).
4. Vector indexes (MongoDB Atlas UI — requires Atlas Search tier M10+; `jobs.embedding`, `candidate_graphs.embedding`).
5. Redis key prefix conventions (document only; Redis is schemaless).
6. **`DataInitializer` seed run** — must execute before any job normalization or matching:
   - `skill_taxonomy` must be populated before `JobNormalizer` maps skills.
   - `role_taxonomy` must be populated before `RoleFitClassifier` runs.
   - `JobSourceConfig` (Greenhouse board tokens, Saramin key) must exist before collectors run.

> Workers (`JobNormalizationWorker`, `MatchRecalculationWorker`) will fail silently if taxonomy collections are empty — they will treat all skills as unrecognized. Always verify seed data before enabling the collection scheduler.
> `GithubSyncWorker` requires the `github_sync_statuses` collection to exist before it can update sync state.

## 5. Local Docker Compose Services

Required:

```text
PostgreSQL 15
MongoDB 6 or later
Redis 7
Ollama optional
```

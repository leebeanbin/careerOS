# CareerOS Data Engineering Specification v1.0

## 1. Data Architecture

CareerOS needs two main data flows:

```text
Candidate Data Flow
  Resume + GitHub -> Candidate Graph

Job Market Data Flow
  External Sources -> Raw Jobs -> Normalized Jobs -> Search and Matching
```

## 2. Storage

### MongoDB Collections

- users
- candidates
- resumes
- github_profiles
- github_repositories
- candidate_graphs
- raw_jobs
- jobs
- matches
- advisor_reports
- saved_jobs
- apply_clicks
- collection_runs
- skill_taxonomy
- role_taxonomy

### Redis

Used for:

- Queues
- Short-lived cache
- Rate limit counters
- Job collection locks

## 3. Candidate Collections

### candidates

Thin registration record — one document per user. Active graph is tracked via `active: true` on `candidate_graphs`, not via a pointer here.

```json
{
  "_id": "cand_001",
  "userId": 42,
  "createdAt": "2026-06-17T13:00:00",
  "updatedAt": "2026-06-17T13:00:00"
}
```

Indexes:

```text
userId unique
```

### candidate_graphs

```json
{
  "_id": "graph_003",
  "userId": 42,
  "version": 3,
  "active": true,
  "status": "READY",
  "skills": [],
  "projects": [],
  "preferences": {},
  "embedding": [],
  "createdAt": "2026-06-17T13:00:00"
}
```

Indexes:

```text
userId + version unique
userId + active
vector index on embedding (1536 dims, cosine — see spec 11 §2)
```

## 4. Resume Collections

### resumes

```json
{
  "_id": "resume_001",
  "userId": 42,
  "fileName": "resume.pdf",
  "fileKey": "resumes/42/20260617-a1b2c3d4.pdf",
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

```text
userId + createdAt
status
```

## 5. GitHub Collections

### github_profiles

```json
{
  "_id": "github_profile_001",
  "userId": 42,
  "username": "octocat",
  "connectedByOAuth": true,
  "lastSyncedAt": "2026-06-17T13:00:00+09:00"
}
```

### github_repositories

```json
{
  "_id": "repo_001",
  "userId": 42,
  "githubRepoId": 123,
  "name": "travel-mate",
  "fullName": "octocat/travel-mate",
  "defaultBranch": "main",
  "languages": {
    "Java": 0.8,
    "JavaScript": 0.2
  },
  "analysisHash": "sha256_content_hash",
  "analysisResult": {},
  "lastAnalyzedAt": "2026-06-17T13:00:00+09:00"
}
```

Indexes:

```text
userId
githubRepoId unique
userId + lastAnalyzedAt
analysisHash
```

## 6. Job Collections

### raw_jobs

Raw jobs preserve source data.

```json
{
  "_id": "raw_job_001",
  "source": "GREENHOUSE",
  "sourceJobId": "123",
  "sourceUrl": "https://boards.greenhouse.io/example/jobs/123",
  "payload": {},
  "contentHash": "sha256_hash",
  "collectedAt": "2026-06-17T13:00:00+09:00",
  "normalized": false,
  "normalizationStatus": "PENDING"
}
```

`normalizationStatus` values:

```text
PENDING       — collected, not yet sent for normalization
IN_PROGRESS   — normalization job is running
NORMALIZED    — normalization succeeded; corresponding Job document exists
FAILED        — normalization failed after max retries
NEEDS_REVIEW  — AI normalization completed but low-confidence fields detected
```

See `JobNormalizationStatus` enum in `domain/job/entity/`.

Indexes:

```text
source + sourceJobId unique
source + collectedAt
contentHash
```

### jobs

```json
{
  "_id": "job_001",
  "rawJobId": "raw_job_001",
  "source": "GREENHOUSE",
  "sourceJobId": "123",
  "sourceUrl": "https://boards.greenhouse.io/example/jobs/123",
  "applyUrl": "https://boards.greenhouse.io/example/jobs/123",
  "company": {
    "name": "Example Inc."
  },
  "title": "Backend Engineer",
  "description": "string",
  "roleCategory": "BACKEND_ENGINEER",
  "country": "US",
  "remoteType": "REMOTE",
  "employmentType": "FULL_TIME",
  "experienceLevel": "JUNIOR",
  "requiredSkills": [],
  "preferredSkills": [],
  "embedding": [],
  "status": "ACTIVE",
  "postedAt": "2026-06-17T13:00:00+09:00",
  "collectedAt": "2026-06-17T13:00:00+09:00",
  "normalizedAt": "2026-06-17T13:00:00+09:00"
}
```

Indexes:

```text
source + sourceJobId unique
status + postedAt
country + roleCategory + employmentType
remoteType
experienceLevel
requiredSkills.skillId
vector index on embedding
Atlas Search index on title, description, company.name, requiredSkills.name
```

## 7. Matching Collections

### matches

```json
{
  "_id": "match_001",
  "userId": 42,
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
  "explanation": "string",
  "calculatorVersion": "v1",
  "calculatedAt": "2026-06-17T13:00:00",
  "createdAt": "2026-06-17T13:00:00",
  "updatedAt": "2026-06-17T13:00:00"
}
```

Indexes:

```text
userId + score
userId + jobId unique
userId + createdAt
jobId
```

## 8. Collector Architecture

Collectors should be independent adapters.

```text
JobCollector
├── GreenhouseCollector
├── LeverCollector
├── AshbyCollector
└── SaraminCollector
```

Collector interface:

```java
public interface JobCollector {
    JobSource source();
    boolean supports(JobSource source);
    CollectionResult collect(JobCollectionRequest request);
}
```

## 9. Collection Schedule

MVP:

```text
Greenhouse: every 30 minutes
Lever: every 30 minutes
Ashby: every 30 minutes
Saramin: every 60 minutes
```

Use distributed locks to prevent duplicate runs.

## 10. Job Ingestion Pipeline

```text
Scheduled Collector Run
  -> Fetch Raw Jobs
  -> Save Raw Jobs (RawJobRepository.upsert)
  -> Detect Changed Content (contentHash comparison)
  -> Publish RawJobCollectedEvent (new or changed jobs only)
  -> JobEventListener receives RawJobCollectedEvent
     -> Pushes JobNormalizationMessage to queue:job-normalization
  -> JobNormalizationWorker polls queue:job-normalization
     -> Calls JobNormalizer.normalize(rawJobId)
     -> Sets normalizationStatus=IN_PROGRESS on RawJob
     -> AI extraction + validation
     -> Upsert Job document
     -> Sets normalizationStatus=NORMALIZED (or FAILED/NEEDS_REVIEW)
     -> Generates and stores job embedding (see section 23)
     -> Publishes JobNormalizedEvent
  -> JobNormalizedEvent triggers match recalculation queue
```

`RawJobCollectedEvent` is published by `JobCollectionServiceImpl` after each successful upsert that results in a new or changed document. It carries `rawJobId` and `source`. `JobEventListener` is the Spring `@EventListener` that translates it into a Redis queue push.

## 11. Deduplication

Deduplication levels:

1. Source-level duplicate:
   - Same source and sourceJobId.

2. Content-level duplicate:
   - Same contentHash.

3. Cross-source duplicate:
   - Same company, title, location, and similar description.

MVP should implement source-level and content-level deduplication first.

### Upsert vs Skip Decision

When a collector saves a raw job, `RawJobRepository.upsert()` applies this logic:

```text
Lookup by (source, sourceJobId):

  Not found:
    -> Insert new RawJob with normalizationStatus=PENDING
    -> Publish RawJobCollectedEvent (triggers normalization)

  Found, contentHash unchanged:
    -> Skip: do not update document, do not re-queue normalization
    -> Increment skippedCount on CollectionRun

  Found, contentHash changed:
    -> Update payload, contentHash, collectedAt, set normalizationStatus=PENDING
    -> Publish RawJobCollectedEvent (triggers re-normalization)
    -> Increment updatedCount on CollectionRun
```

`contentHash` is a SHA-256 digest of the raw payload bytes. It is computed by the collector before saving.

## 12. Search Strategy

### Keyword Search

Use MongoDB Atlas Search for:

- Title
- Description
- Company
- Skills

Atlas Search index and vector index definitions for the `jobs` collection are specified in `docs/specs/11_Database_Index_And_Migration_Spec.md` section 2 (`jobs`). Index creation is step 4 in the migration order defined in spec 11 section 4. Atlas Search requires MongoDB Atlas tier M10 or higher. Do not duplicate index definitions here — spec 11 is the authoritative source.

### Vector Search

Use embeddings for:

- Semantic job search
- Candidate-to-job similarity
- Similar job discovery

### Filters

Apply deterministic filters for:

- Country
- Employment type
- Remote type
- Experience level
- Source
- Active status

## 13. Redis Queues

Queues:

```text
resume-analysis
github-sync
job-normalization
match-recalculation
advisor-report-generation
```

Payload should include IDs, not full objects.

Example:

```json
{
  "resumeId": "resume_001",
  "userId": 42
}
```

## 14. Observability

Track:

- Collector run duration
- Jobs collected by source
- Normalization success rate
- AI extraction failure rate
- Match calculation duration
- Search latency
- Advisor generation latency

Logs must include:

- traceId
- userId when user-specific
- source when collection-specific
- jobId when job-specific

## 15. Data Retention

Recommended:

- Resume files: until user deletes account or resume.
- Raw jobs: 180 days.
- Inactive normalized jobs: 365 days.
- Advisor reports: 365 days.
- Apply clicks: until account deletion.

## 16. MVP Data Priorities

Build in this order:

1. Candidate and resume collections.
2. Job and raw job collections.
3. Skill taxonomy.
4. Match collection.
5. Search indexes.
6. Candidate and job embeddings.
7. Advisor reports.

## 17. Collector Source Details

### Greenhouse

Greenhouse job boards often expose structured job board endpoints.

Collected fields:

- Company board token.
- Job ID.
- Title.
- Location.
- Department.
- Absolute URL.
- Updated timestamp if available.
- Content body.

Notes:

- The system needs a list of target company board tokens.
- A seed list should be maintained manually first.
- Later, company discovery can be automated.

### Lever

Lever postings are typically accessible through company-specific endpoints.

Collected fields:

- Posting ID.
- Text.
- Categories.
- Location.
- Commitment.
- Team.
- Apply URL.

Notes:

- Lever is useful for startup and global roles.
- Normalize `commitment` into employment type.

### Ashby

Ashby is common among modern startups.

Collected fields:

- Job ID.
- Title.
- Department.
- Location.
- Employment type if available.
- Job description.
- Apply URL.

Notes:

- Endpoint availability can vary by company board configuration.
- Keep collector adapter isolated.

### Saramin

Saramin is important for Korean job postings if API access is available.

Collected fields:

- Job ID.
- Company.
- Title.
- Region.
- Job type.
- Experience.
- Close date.
- URL.

Notes:

- API key and usage limits must be handled.
- Korean language normalization is required.

## 18. Source Policy Matrix

| Source | Priority | Access Type | MVP | Risk |
|---|---:|---|---|---|
| Greenhouse | High | Board API/structured endpoints | Yes | Low |
| Lever | High | Structured endpoints | Yes | Low |
| Ashby | Medium | Structured endpoints | Maybe | Medium |
| Saramin | High KR | Official API if approved | Yes if key | Low-Medium |
| Wanted | Medium KR | Limited/uncertain | Later | Medium |
| JobKorea | Medium KR | Unclear | Later | Medium |
| LinkedIn | High value | Restricted | No MVP | High |
| Indeed | Medium | Restricted/changed | No MVP | High |

## 19. Collection Run Model

### collection_runs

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

Statuses:

```text
STARTED
SUCCESS
PARTIAL_SUCCESS
FAILED
```

Rules:

- A source run can be partial success.
- Each run must record counts.
- Each run must be queryable for debugging.

`CollectionRun` schema is the authoritative definition in `docs/specs/11_Database_Index_And_Migration_Spec.md` section 2 (`collection_runs`). The document shape here must stay in sync with spec 11.

## 20. Job Freshness and Expiration

Jobs should not remain active forever.

Expiration rules:

- If source provides close date, expire after close date.
- If source no longer returns the job for N consecutive runs, mark `EXPIRED`.
- If source returns 404 for source URL, mark `EXPIRED`.
- If no freshness signal exists, expire after configurable days.

Recommended defaults:

```text
Greenhouse: expire after missing 3 runs
Lever: expire after missing 3 runs
Ashby: expire after missing 3 runs
Saramin: use close date when provided
Unknown: expire after 45 days
```

### Tracking Consecutive Missing Runs

The `Job` document carries two fields for tracking source absence:

```json
{
  "lastSeenRunId": "run_042",
  "consecutiveMissingRuns": 0
}
```

After each successful collector run for a source:

```text
1. Mark all active jobs for that source with lastSeenRunId = current runId.
   (Only update jobs that appeared in the current fetch result.)

2. For every active job NOT seen in this run:
   -> consecutiveMissingRuns += 1

3. If consecutiveMissingRuns >= threshold (3 for Greenhouse/Lever/Ashby):
   -> Set status = EXPIRED
   -> Publish JobExpiredEvent
```

`JobCollectionServiceImpl` executes steps 2 and 3 after the collector returns. The expiration threshold is configurable per source in `JobSourceConfig`.

## 21. Match Recalculation Strategy

Recalculate matches when:

- Candidate Graph changes.
- New job becomes active.
- Existing job content changes.
- MatchCalculator version changes.
- Skill taxonomy changes.

Avoid full recalculation every time.

Strategies:

### Candidate Graph Changed

```text
CandidateGraphUpdatedEvent
  -> find active jobs matching broad candidate role/skill filters
  -> recalculate only candidate-job pairs
```

### New Job Active

```text
JobNormalizedEvent
  -> find candidates whose preferences and skills broadly match
  -> calculate matches
```

### Calculator Version Changed

```text
Batch job
  -> mark old matches stale
  -> recalculate in chunks
```

## 22. Batch Chunking

Use chunk-based processing for large jobs.

Defaults:

```text
Job normalization chunk: 100
Match recalculation chunk: 500 candidate-job pairs
Advisor generation chunk: 50 candidates
```

Each chunk should:

- Be idempotent.
- Record progress.
- Retry independently.

## 23. Embedding Strategy

Embedding model: `text-embedding-3-small` (1536 dimensions, cosine similarity).
Authoritative model details are in `docs/specs/04_AI_Architecture.md` section 21.

### Candidate Embedding Text

Generate candidate embedding from:

```text
Role summary
Skills (name + confidence)
Projects
Experience summary
Preferences
```

Do not include:

- Email
- Phone
- Private tokens
- Raw resume text with unnecessary PII

### Job Embedding Text

Generate job embedding from:

```text
Title
Role category
Description summary
Required skills
Preferred skills
```

### When Job Embedding Is Generated

Job embedding is generated inside `JobNormalizationWorker` immediately after a `Job` document is successfully upserted (normalizationStatus transitions to `NORMALIZED`). The sequence is:

```text
1. AI normalization completes -> Job upserted.
2. JobNormalizationWorker calls AiStructuredExtractor to generate embedding
   from the concatenated fields listed above.
3. embedding, embeddingModel, embeddingVersion, embeddedAt are written
   to the Job document in a second update.
4. JobNormalizedEvent is published after embedding write completes.
```

Embedding is NOT regenerated when `normalizationStatus` is `NEEDS_REVIEW` — it must be triggered manually or after a human corrects the job fields.

### Embedding Refresh

Refresh when:

- Candidate Graph version changes.
- Job normalized content changes.
- Embedding model version changes.

Store:

```text
embedding
embeddingModel
embeddingVersion
embeddedAt
```

## 24. Search Ranking

Ranking can combine:

```text
textScore
vectorScore
matchScore
freshnessScore
preferenceScore
```

Recommended formula for authenticated users:

```text
rank =
  matchScore * 0.45
  + textScore * 0.20
  + vectorScore * 0.20
  + freshnessScore * 0.10
  + preferenceScore * 0.05
```

For unauthenticated or graph-incomplete users:

```text
rank =
  textScore * 0.50
  + vectorScore * 0.30
  + freshnessScore * 0.20
```

## 25. Data Quality Checks

### Raw Job

- Source exists.
- Source URL exists.
- Payload is not empty.
- Content hash exists.

### Normalized Job

- Title exists.
- Company exists.
- Role category exists or marked unknown.
- Source URL exists.
- Description has minimum length.
- Skills are normalized where possible.

### Candidate Graph

- Candidate ID exists.
- Version exists.
- Skills have confidence.
- Evidence references valid source.
- Embedding version exists if embedding exists.

## 26. Privacy and PII

PII fields:

- Name.
- Email.
- Phone.
- Resume file.
- GitHub OAuth token.
- Private repository metadata.

Rules:

- Do not log raw resume text.
- Do not log OAuth tokens.
- Do not include PII in embeddings unless required.
- Separate analytics events from personal data where possible.
- Provide account deletion path in later phase.

## 27. Operational Dashboards

Create internal dashboards for:

- Collector health by source.
- AI failure rate.
- Resume analysis queue depth.
- Job normalization queue depth.
- Match recalculation queue depth.
- Search latency.
- Top error codes.
- Apply click count.

## 28. Data Engineering Test Cases

### Collector

- Should upsert duplicate source job.
- Should preserve raw payload.
- Should continue when one job payload fails.
- Should mark run partial success when some jobs fail.

### Normalization

- Should normalize active job from raw payload.
- Should mark needs review for low-confidence role.
- Should not regenerate unchanged normalized job.

### Search

- Should filter by country and role.
- Should return active jobs only.
- Should sort by match score for authenticated user.
- Should support cursor pagination without duplicates.

### Match Pipeline

- Should recalculate matches for changed candidate graph.
- Should recalculate matches for newly active job.
- Should mark old matches stale on calculator version change.

## 29. Initial Seed Data

Skill taxonomy seed:

- Java
- Spring Boot
- Spring Security
- JPA
- Hibernate
- PostgreSQL
- MySQL
- Redis
- MongoDB
- Docker
- Kubernetes
- AWS
- GitHub Actions
- React
- TypeScript
- Python
- FastAPI

Role taxonomy seed:

- Backend Engineer
- Frontend Engineer
- Full Stack Engineer
- DevOps Engineer
- Cloud Engineer
- Data Engineer
- Machine Learning Engineer
- AI Engineer
- Mobile Engineer
- QA Engineer
- Technical Consultant
- Solutions Engineer

Job source seed:

- GREENHOUSE
- LEVER
- ASHBY
- SARAMIN

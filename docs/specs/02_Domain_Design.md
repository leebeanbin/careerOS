# CareerOS Domain Design v1.0

## 1. DDD Approach

CareerOS uses simple DDD. Packages are divided by business domain, and each domain owns its aggregate, domain services, application services, repositories, and DTOs.

The goal is not ceremonial DDD. The goal is clear responsibility boundaries.

## 2. Bounded Contexts

```text
Candidate Context
Job Context
Matching Context
Advisor Context
Notification Context
```

## 2a. User Aggregate

User is the authentication and identity root. It lives in `global/security` and is referenced by other contexts via `userId` (Long).

### Aggregate Root

User

### Fields

```text
userId       Long     (PK, auto-increment)
email        String   (unique)
provider     OAuthProvider  (GITHUB | GOOGLE | LOCAL)
providerId   String   (OAuth subject, unique per provider)
role         UserRole (USER | ADMIN)
createdAt    Instant
```

### Key Invariants

- `(provider, providerId)` pair is unique across all users.
- Email is immutable after creation.
- A User has exactly one Candidate (created eagerly on first login).
- Password is stored only for `LOCAL` provider users; OAuth users have no password field.

## 3. Candidate Context

### Responsibility

Understand the user as a career candidate.

### Aggregate Root

Candidate

### Entities

- Resume
- GithubProfile
- Project
- CandidatePreference

### Value Objects

- Skill
- SkillEvidence
- CareerLevel
- CountryPreference
- EmploymentPreference
- SourceReference

### Domain Services

- CandidateGraphBuilder
- ResumeSkillExtractor
- GithubEvidenceExtractor
- CareerLevelClassifier

### CandidatePreference Defaults

`CandidatePreference.defaultPreference()` returns:

```text
countries: []               (empty = all countries accepted)
employmentTypes: [FULL_TIME, INTERNSHIP]
remoteTypes: [REMOTE, HYBRID, ONSITE]
roleCategories: []          (empty = all role categories accepted)
experienceLevels: []        (empty = all levels accepted)
```

Empty list means "no filter" — i.e., the candidate accepts any value for that dimension.
Non-empty list means "only these values".

### Key Invariants

- A Candidate belongs to exactly one user.
- A Resume analysis result cannot update Candidate Graph if its status is failed.
- Skill confidence must be between 0 and 1.
- Evidence must reference a source.
- A Candidate can have only one active Candidate Graph version.

### Candidate Aggregate Example

```json
{
  "userId": 42,
  "version": 3,
  "active": true,
  "status": "READY",
  "skills": [
    {
      "skillId": "skill_spring_boot",
      "name": "Spring Boot",
      "confidence": 0.94,
      "evidenceCount": 7,
      "sources": ["RESUME", "GITHUB"]
    }
  ],
  "projects": [
    {
      "projectId": "project_001",
      "name": "travel-mate",
      "skills": ["Spring Boot", "Redis", "PostgreSQL"]
    }
  ],
  "preferences": {
    "countries": ["KR", "US", "SG"],
    "employmentTypes": ["INTERNSHIP", "FULL_TIME"],
    "remoteTypes": ["REMOTE", "HYBRID"],
    "roleCategories": ["BACKEND_ENGINEER"]
  }
}
```

## 4. Job Context

### Responsibility

Understand the job market.

### Aggregate Root

Job

### Entities

- Company
- JobSource
- RawJob

### Value Objects

- JobSkill
- SalaryRange
- Location
- RemoteType
- EmploymentType
- ExperienceLevel
- ApplyLink

### Domain Services

- JobNormalizer
- RoleCategoryClassifier
- JobSkillExtractor
- DuplicateJobDetector

### Value Object: SavedJob

`SavedJob` is a value object owned by the Job Context that records a user's bookmark of a job.

```text
userId   Long    (required)
jobId    String  (required)
savedAt  Instant (set at creation)
```

Invariants:
- `(userId, jobId)` pair is unique — saving the same job twice is idempotent (returns existing record).
- A `SavedJob` can only reference an existing, non-expired Job.

### Key Invariants

- A normalized Job must reference one RawJob.
- A Job must have a source and source URL.
- A Job without apply URL can be searchable but cannot show "Apply" CTA.
- Duplicate jobs should be merged or linked by canonical group.

### Job Aggregate Example

```json
{
  "jobId": "job_001",
  "source": "GREENHOUSE",
  "sourceUrl": "https://boards.greenhouse.io/example/jobs/123",
  "applyUrl": "https://boards.greenhouse.io/example/jobs/123",
  "company": {
    "name": "Example Inc."
  },
  "title": "Backend Engineer",
  "roleCategory": "BACKEND_ENGINEER",
  "country": "US",
  "remoteType": "REMOTE",
  "employmentType": "FULL_TIME",
  "experienceLevel": "JUNIOR",
  "requiredSkills": [
    {
      "skill": "Java",
      "weight": 0.9
    }
  ]
}
```

## 5. Matching Context

### Responsibility

Connect candidates to jobs.

### Aggregate Root

Match

### Value Objects

- MatchScore
- SkillMatch
- SkillGap
- EvidenceMatch
- MatchReason

### Domain Services

- MatchCalculator
- SkillMatchScorer
- EvidenceMatchScorer
- PreferenceMatchScorer
- MatchExplanationBuilder

### Match Status Lifecycle

```text
[initial]
   |
   v
 STALE ──────────────────────────────────────────────────────► STALE
   |  (Candidate Graph version changes or Job contentHash changes)
   |
   v
CALCULATING
   |         \
   v          v
CALCULATED   FAILED
   |
   v (score > 70)
STRONG_MATCH
```

Transition rules:
- `STALE`: starting state, or set when `candidateGraphVersion` changes or `jobContentHash` changes.
- `CALCULATING`: set when `MatchRecalculationWorker` picks up the job.
- `CALCULATED`: set after `MatchCalculator.calculate()` succeeds (score <= 70).
- `STRONG_MATCH`: set when `MatchCalculator.calculate()` succeeds and score > 70.
- `FAILED`: set when calculation throws and retry budget is exhausted.
- A `FAILED` match can be retried; it re-enters `STALE` after the source data is refreshed.

### Key Invariants

- Match score must be between 0 and 100.
- A Match belongs to one Candidate and one Job.
- A Match must store calculator version.
- Explanation must be generated from stored match details, not only from free-form AI output.

### Match Scoring v1

```text
Total Score =
  Skill Match        45%
  Evidence Match     25%
  Role Fit           15%
  Preference Fit     10%
  Freshness           5%
```

Skill Match:

```text
sum(candidateSkillConfidence * jobSkillWeight) / sum(jobSkillWeight)
```

Evidence Match:

```text
Resume evidence + GitHub evidence + project evidence
```

Preference Fit:

```text
country + remote type + employment type + career level
```

## 6. Advisor Context

### Responsibility

Translate data into career guidance.

### Aggregate Root

AdvisorReport

### Entities

- AdvisorRecommendation
- GrowthPlan
- MarketInsight

### Domain Services

- AdvisorReportGenerator
- SkillGapAnalyzer
- MarketTrendAnalyzer
- NextActionPlanner

### Key Invariants

- AdvisorReport must reference Candidate Graph version.
- AdvisorReport must reference job data snapshot time.
- Recommendations should be reproducible from Match and MarketInsight data.

### Advisor Report Example

```json
{
  "userId": 42,
  "candidateGraphId": "graph_003",
  "candidateGraphVersion": 3,
  "summary": "You are currently strongest for backend engineer roles.",
  "newJobsFound": 42,
  "strongMatches": 7,
  "applyNow": 3,
  "skillGaps": [
    {
      "skill": "Docker",
      "marketDemand": 0.63,
      "candidateEvidence": "NONE",
      "priority": "HIGH"
    }
  ]
}
```

## 7. Notification Context

### Responsibility

Notify users about meaningful career events.

### Aggregate Root

Notification

### Entity Fields

```text
notificationId   String  (UUID)
userId           Long
type             NotificationType  (STRONG_MATCH_FOUND | WEEKLY_REPORT_READY | RESUME_ANALYSIS_FAILED | GITHUB_SYNC_FAILED | NEW_APPLY_NOW_RECOMMENDATION)
message          String  (human-readable notification text)
metadata         Map     (e.g. {"jobId": "job_001"} or {"reportId": "advisor_report_001"})
read             Boolean (default false)
createdAt        Instant
```

### Key Invariants

- A Notification belongs to exactly one user.
- Notifications are append-only; once created they are never updated except to mark `read = true`.
- `metadata.jobId` is required for `STRONG_MATCH_FOUND` and `NEW_APPLY_NOW_RECOMMENDATION`.
- `metadata.reportId` is required for `WEEKLY_REPORT_READY`.

### Events That Can Notify

- Strong match found
- Weekly report generated
- Resume analysis failed
- GitHub sync failed
- New apply-now recommendation

## 8. Domain Events

### Candidate Events

- ResumeUploadedEvent
- ResumeAnalysisStartedEvent
- ResumeAnalyzedEvent
- ResumeAnalysisFailedEvent
- ResumeActivatedEvent
- GithubConnectedEvent
- GithubDisconnectedEvent
- GithubSyncStartedEvent
- GithubSyncedEvent
- GithubSyncFailedEvent
- CandidateGraphUpdatedEvent

### Job Events

- JobCollectionStartedEvent
- RawJobCollectedEvent
- JobNormalizedEvent
- JobCollectionFailedEvent

### Matching Events

- MatchCalculationStartedEvent
- MatchCalculatedEvent
- StrongMatchFoundEvent

### Advisor Events

- AdvisorReportRequestedEvent
- AdvisorReportGeneratedEvent

### Notification Events

- NotificationCreatedEvent

### SavedJob Events

- JobSavedEvent
- JobUnsavedEvent

### User Events

- UserCreatedEvent
- UserUpdatedEvent
- UserDeactivatedEvent

## 9. Event Flow

### Resume Flow

```text
ResumeUploadedEvent
  -> ResumeAnalysisStartedEvent
  -> ResumeAnalyzedEvent
  -> CandidateGraphUpdatedEvent
  -> MatchCalculationStartedEvent
  -> MatchCalculatedEvent
  -> AdvisorReportRequestedEvent
```

### Job Flow

```text
JobCollectionStartedEvent
  -> RawJobCollectedEvent
  -> JobNormalizedEvent
  -> MatchCalculationStartedEvent
```

## 9a. Taxonomy Context

### Responsibility

Provide a canonical, versioned vocabulary for skills and job role categories used across all contexts.

### Aggregate Root

SkillTaxonomy (for skills) and RoleCategoryTaxonomy (for role categories) — both are read-heavy, write-rare aggregates owned by the platform team.

### Key Invariants

- Every `skillId` referenced by a Candidate, Job, or Match must exist in SkillTaxonomy.
- Aliases within a taxonomy entry must be unique across all entries (no two skills share the same alias).
- Taxonomy updates increment a `taxonomyVersion`; a version change triggers staleness on Candidate Graph and Match.

## 10. Skill Taxonomy

### Domains

- Backend
- Frontend
- Mobile
- DevOps
- Cloud
- Data
- AI
- Security
- QA
- Game
- Embedded
- Product
- Design

### Skill Entity

```json
{
  "skillId": "skill_spring_boot",
  "name": "Spring Boot",
  "aliases": ["SpringBoot", "Spring"],
  "domain": "Backend",
  "category": "Framework",
  "relatedSkills": ["Spring Security", "Spring Data JPA", "Hibernate"]
}
```

## 11. Job Taxonomy

### Role Categories

- Backend Engineer
- Frontend Engineer
- Full Stack Engineer
- Mobile Engineer
- DevOps Engineer
- Cloud Engineer
- Data Engineer
- Machine Learning Engineer
- AI Engineer
- Security Engineer
- QA Engineer
- Product Manager
- Technical Consultant
- Solutions Engineer

### Role Alias Example

```json
{
  "roleCategory": "BACKEND_ENGINEER",
  "aliases": [
    "Backend Engineer",
    "Backend Developer",
    "Server Engineer",
    "Java Backend Developer",
    "Software Engineer Backend"
  ]
}
```

## 12. Aggregate Method Design

### Candidate

Candidate should expose behavior, not only getters and setters.

Recommended methods:

```text
uploadResume(resume)
markResumeAnalyzed(resumeAnalysis)
connectGithub(githubProfile)
syncGithubEvidence(evidenceList)
updatePreferences(preferences)
rebuildGraph(candidateGraph)
markGraphReady(graphId)
```

Business rules:

- `rebuildGraph` must only accept a graph generated from valid sources.
- `markResumeAnalyzed` must verify that the resume belongs to the candidate.
- `syncGithubEvidence` must reject evidence without repository reference.

### Job

Recommended methods:

```text
normalize(normalizationResult)
markActive()
markNeedsReview(reason)
markExpired()
updateApplyLink(applyLink)
```

Business rules:

- A job can be `ACTIVE` only when required normalized fields exist.
- A job can have missing applyUrl but must expose `canApply = false`.
- A raw job content update should create a new normalization attempt.

### Match

Recommended methods:

```text
calculate(scoreBreakdown)
markStale(reason)
fail(reason)
explain(matchExplanation)
```

Business rules:

- A match is stale when Candidate Graph version changes.
- A match is stale when Job contentHash changes.
- Explanation cannot exist before score calculation.

### AdvisorReport

Recommended methods:

```text
generate(summary, recommendations, marketInsights)
markStale(reason)
publish()
```

Business rules:

- A report must reference Candidate Graph ID.
- A report must reference a job snapshot timestamp.
- Published reports are immutable.

## 13. Candidate Graph Detailed Model

Candidate Graph is the core domain object. It is a compiled representation of user career data.

### Graph Sections

```text
CandidateGraph
├── IdentitySummary
├── SkillProfile
├── ProjectProfile
├── ExperienceProfile
├── EducationProfile
├── EvidenceProfile
├── RoleFitProfile
├── PreferenceProfile
└── EmbeddingProfile
```

### SkillProfile

```json
{
  "skills": [
    {
      "skillId": "skill_spring_boot",
      "name": "Spring Boot",
      "domain": "Backend",
      "category": "Framework",
      "confidence": 0.94,
      "evidenceCount": 7,
      "evidenceStrength": "STRONG",
      "sources": ["RESUME", "GITHUB"],
      "lastSeenAt": "2026-06-17T13:00:00+09:00"
    }
  ]
}
```

### Evidence Strength

```text
NONE
WEAK
MEDIUM
STRONG
```

Rules:

- `NONE`: Skill is inferred from preference only or not present.
- `WEAK`: Skill appears as a keyword without project context.
- `MEDIUM`: Skill appears in resume project description or GitHub README.
- `STRONG`: Skill appears in dependency files, source paths, configuration files, or repeated project evidence.

## 14. Evidence Domain

Evidence is what makes CareerOS different from generic job recommendation.

### Evidence Types

```text
RESUME_TEXT
RESUME_PROJECT
GITHUB_README
GITHUB_DEPENDENCY
GITHUB_SOURCE_STRUCTURE
GITHUB_WORKFLOW
GITHUB_DOCKER
USER_DECLARED
```

### Evidence Rules

- Every evidence item must have a source.
- GitHub evidence must have repository identifier.
- Resume evidence must have resumeId.
- Evidence confidence can be updated by later analysis.
- Evidence should be append-only where possible for auditability.

### Evidence Example

```json
{
  "evidenceId": "evidence_001",
  "userId": 42,
  "skillId": "skill_redis",
  "sourceType": "GITHUB_DEPENDENCY",
  "sourceId": "repo_001",
  "sourcePath": "build.gradle",
  "snippet": "implementation 'org.springframework.boot:spring-boot-starter-data-redis'",
  "confidence": 0.96,
  "createdAt": "2026-06-17T13:00:00+09:00"
}
```

## 15. Matching Domain Details

### Skill Match

Skill match compares normalized job skills against Candidate Graph skills.

Inputs:

- Job required skills.
- Job preferred skills.
- Candidate skills.
- Skill aliases.
- Related skills.

Rules:

- Required skills weigh more than preferred skills.
- Alias match counts as exact match.
- Related skill match counts partially.
- Skills with weak evidence should receive lower contribution.

### Evidence Match

Evidence match answers:

```text
Can the candidate prove this skill?
```

Evidence weights:

```text
GITHUB_DEPENDENCY        high
GITHUB_SOURCE_STRUCTURE  medium
GITHUB_README            medium
RESUME_PROJECT           medium
RESUME_TEXT              low-medium
USER_DECLARED            low
```

### Preference Match

Preference match includes:

- Country preference.
- Remote preference.
- Employment type.
- Internship or full-time.
- Visa sponsorship if known.
- Salary if known.

### Role Fit

Role fit compares candidate role profile against job role category.

Example:

```json
{
  "roleCategory": "BACKEND_ENGINEER",
  "fitScore": 0.91,
  "supportingSkills": ["Java", "Spring Boot", "Redis", "PostgreSQL"],
  "weakSignals": ["Docker", "AWS"]
}
```

## 16. Domain Event Payloads

### ResumeUploadedEvent

```json
{
  "eventId": "event_001",
  "eventType": "ResumeUploadedEvent",
  "userId": 42,
  "resumeId": "resume_001",
  "occurredAt": "2026-06-17T13:00:00+09:00"
}
```

> NOTE: field is `userId` (Long), not `candidateId`. Payload matches `new ResumeUploadedEvent(userId, resumeId)` in spec 13.

### CandidateGraphUpdatedEvent

```json
{
  "eventId": "event_002",
  "eventType": "CandidateGraphUpdatedEvent",
  "userId": 42,
  "candidateGraphId": "graph_003",
  "version": 3,
  "reason": "RESUME_ANALYZED",
  "occurredAt": "2026-06-17T13:00:00+09:00"
}
```

### JobNormalizedEvent

```json
{
  "eventId": "event_003",
  "eventType": "JobNormalizedEvent",
  "jobId": "job_001",
  "rawJobId": "raw_job_001",
  "source": "GREENHOUSE",
  "occurredAt": "2026-06-17T13:00:00+09:00"
}
```

### ResumeAnalysisStartedEvent

```text
resumeId   String  — ID of the resume being analyzed
userId     Long    — owner of the resume
```

### ResumeAnalyzedEvent

```text
resumeId   String  — ID of the analyzed resume
userId     Long    — owner of the resume
```

### ResumeAnalysisFailedEvent

```text
resumeId      String  — ID of the resume that failed analysis
userId        Long    — owner of the resume
errorMessage  String  — human-readable failure reason
```

### ResumeActivatedEvent

```text
resumeId   String  — ID of the resume that was set as active
userId     Long    — owner of the resume
```

### GithubConnectedEvent

```text
githubProfileId   String   — ID of the saved GithubProfile
userId            Long     — user who connected GitHub
connectedByOAuth  Boolean  — true if OAuth token flow was used; false if public username
```

### GithubDisconnectedEvent

```text
githubProfileId   String  — ID of the removed GithubProfile
userId            Long    — user who disconnected GitHub
```

### GithubSyncStartedEvent

```text
syncId   String  — unique ID for this sync run
userId   Long    — user whose GitHub is being synced
```

### GithubSyncedEvent

```text
syncId          String  — unique ID for this sync run
userId          Long    — user whose GitHub was synced
analyzedCount   Int     — number of repositories successfully analyzed
skippedCount    Int     — number of repositories skipped (filtered out or empty)
```

### GithubSyncFailedEvent

```text
syncId        String  — unique ID for the failed sync run
userId        Long    — user whose GitHub sync failed
errorMessage  String  — human-readable failure reason
```

### RawJobCollectedEvent

```text
rawJobId      String  — ID of the persisted RawJob document
source        String  — job source identifier (e.g. GREENHOUSE, LEVER)
sourceJobId   String  — original job ID from the external source
```

### JobCollectionStartedEvent

```text
runId    String  — unique ID for this collection run
source   String  — job source identifier being collected
```

### JobCollectionFailedEvent

```text
runId         String  — unique ID for the failed collection run
source        String  — job source identifier that failed
errorMessage  String  — human-readable failure reason
```

### MatchCalculatedEvent

```text
matchId   String      — ID of the calculated Match document
userId    Long        — candidate who owns the match
jobId     String      — job the match is for
score     Double      — final match score (0–100)
status    MatchStatus — CALCULATED or STRONG_MATCH
```

### StrongMatchFoundEvent

```text
matchId   String  — ID of the match that crossed the strong-match threshold
userId    Long    — candidate who owns the match
jobId     String  — job that is a strong match
score     Double  — match score (> 70)
```

### MatchCalculationStartedEvent

```text
userId   Long    — candidate for whom the match is being calculated
jobId    String  — job the match is being calculated against
```

### AdvisorReportRequestedEvent

```text
userId             Long    — user requesting the report
candidateGraphId   String  — ID of the CandidateGraph version used as input
```

### AdvisorReportGeneratedEvent

```text
reportId   String  — ID of the generated AdvisorReport document
userId     Long    — user who owns the report
```

### NotificationCreatedEvent

```text
notificationId   String           — UUID of the created Notification
userId           Long             — user to be notified
type             NotificationType — notification category (e.g. STRONG_MATCH_FOUND)
```

### JobSavedEvent

```text
userId    Long    — user who saved the job
jobId     String  — ID of the saved job
savedAt   Instant — timestamp when the job was saved
```

### JobUnsavedEvent

```text
userId   Long    — user who removed the saved job
jobId    String  — ID of the job that was unsaved
```

### UserCreatedEvent

```text
userId   Long    — ID of the newly created user
email    String  — email address registered at signup
```

### UserUpdatedEvent

```text
userId   Long    — ID of the user whose profile was updated
```

### UserDeactivatedEvent

```text
userId   Long    — ID of the user who was deactivated
```

## 17. Domain Test Cases

### Candidate Tests

- Should create candidate with empty graph state.
- Should reject resume analysis from another candidate.
- Should not update active graph when resume analysis fails.
- Should merge resume skills and GitHub evidence.
- Should downgrade skill confidence when evidence is weak.

### Job Tests

- Should normalize raw job into active job.
- Should mark job as needs review when role category is unknown.
- Should keep job searchable even when apply URL is missing.
- Should detect source-level duplicate.

### Match Tests

- Should calculate high score for exact required skill matches.
- Should calculate partial score for related skills.
- Should penalize missing required skills.
- Should increase score when strong GitHub evidence exists.
- Should mark match stale when Candidate Graph version changes.

### Advisor Tests

- Should generate report only when Candidate Graph is ready.
- Should include top missing skills by market demand.
- Should not include unsupported claims.
- Should mark report stale when match data changes significantly.

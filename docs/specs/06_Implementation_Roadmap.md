# CareerOS Implementation Roadmap v1.0

This roadmap converts the specification into buildable milestones.

## 0. External Prerequisites (before writing any code)

Provision these before starting M0:

```text
MongoDB Atlas cluster (M10+ for Vector Search / Atlas Search)
  MONGODB_URI — connection string with credentials

Redis instance (local Docker or Redis Cloud)
  REDIS_HOST, REDIS_PORT

PostgreSQL 15 (local Docker or managed)
  POSTGRES_URL, POSTGRES_USER, POSTGRES_PASSWORD

JWT secret (≥32 bytes random string)
  JWT_SECRET

AI API key (OpenAI or compatible)
  AI_API_KEY

GitHub OAuth App (for GitHub connect feature — needed before M3)
  GITHUB_CLIENT_ID, GITHUB_CLIENT_SECRET
  GITHUB_TOKEN_ENC_KEY (AES-256 random 32-byte key)

Saramin API access key (needed before M5 Saramin collector)
  SARAMIN_ACCESS_KEY
```

Local development: run MongoDB, Redis, PostgreSQL via Docker Compose (`docs/specs/11_Database_Index_And_Migration_Spec.md` section 5). Use `app.security.enabled=false` in `application-local.yml` to bypass JWT.

## 1. Milestone 0: Project Foundation

Goal:

Create a clean Spring Boot backend foundation.

Deliverables:

- Spring Boot project (`build.gradle` with all dependencies).
- Common `ApiResponse<T>` wrapper.
- Global exception handler (7 types + `MaxUploadSizeExceededException` + `AiCallException`).
- `ErrorCode` enum (all codes from spec 03 section 8).
- `CursorEncoder` utility.
- `JwtTokenProvider`, `JwtAuthenticationFilter`, `RedisTokenRepository`, `SecurityConfig`.
- `domain/auth/` — signup, login, reissue, logout APIs.
- `domain/user/` — User JPA entity, UserRepository, signup/profile APIs.
- User profile update API (`PATCH /api/v1/users/me`).
- User account deletion API (`DELETE /api/v1/users/me` — soft-delete, status → DEACTIVATED).
- `UserContext` ThreadLocal.
- `LoggingAspect`, `DistributedLockAspect`.
- MongoDB, Redis, PostgreSQL connections.
- Testcontainers setup (`MongoIntegrationTest` base class).
- `DataInitializer` — seed `skill_taxonomy`, `role_taxonomy`, `JobSourceConfig`.
- Taxonomy read APIs (`GET /api/v1/taxonomy/skills`, `GET /api/v1/taxonomy/roles`).

**Testing gate:** All tests must pass before M1 starts.

Definition of done:

- `POST /api/v1/auth/signup` + `login` + `reissue` + `logout` work end-to-end.
- `GET /api/v1/users/me` returns correct user (auth required).
- Health check at `/actuator/health` returns UP.
- Integration test with Testcontainers MongoDB passes.
- `DataInitializer` seeds taxonomy on startup (verify with `GET /api/v1/taxonomy/skills`).

## 2. Milestone 1: Candidate and Resume

Goal:

Support PDF upload and resume analysis state.

Deliverables:

- `domain/candidate/` — `CandidateGraph` (MongoDB), `CandidatePreference`, `CandidateGraphRepository`.
- Resume entity.
- Resume upload API (`POST /api/v1/resumes`).
- Resume list API (`GET /api/v1/resumes`).
- Resume detail API (`GET /api/v1/resumes/{resumeId}`).
- Resume analysis result API (`GET /api/v1/resumes/{resumeId}/analysis`).
- Resume set-active API (`PATCH /api/v1/resumes/{resumeId}/active` — US-003).
- Resume delete API (`DELETE /api/v1/resumes/{resumeId}`).
- Candidate Graph read API (`GET /api/v1/candidates/me/graph`).
- Candidate preference update API (`PATCH /api/v1/candidates/me/preferences`).
- File storage adapter.
- Resume analysis queue.
- Resume status transitions.
- Resume analysis stub.

Tests:

- Upload valid PDF.
- Reject invalid file.
- Reject oversized file.
- Queue analysis event.
- Preserve candidate state on analysis failure.
- Set active resume triggers Candidate Graph rebuild.
- Cannot set active an un-analyzed resume.

## 3. Milestone 2: Resume AI Analysis

Goal:

Convert uploaded PDF into Candidate Graph v1.

Deliverables:

- PDF text extraction adapter.
- OCR fallback interface.
- AI resume extraction adapter.
- JSON schema validation.
- Skill taxonomy mapping.
- Evidence generation.
- Candidate Graph collection.

Tests:

- Extract text from fixture PDF.
- Parse Korean resume fixture.
- Parse English resume fixture.
- Validate malformed AI output handling.
- Generate skills with evidence.

## 4. Milestone 3: GitHub Analysis

Goal:

Use GitHub as evidence source.

Deliverables:

- GitHub connection API (`POST /api/v1/github/connect`).
- GitHub disconnect API (`DELETE /api/v1/github`).
- GitHub OAuth token storage.
- Public username mode.
- Repository sync (`POST /api/v1/github/sync`).
- Sync status poll API (`GET /api/v1/github/sync/{syncId}`).
- Repository list API (`GET /api/v1/github/repositories`).
- Repository include/exclude API (`PATCH /api/v1/github/repositories/{repositoryId}`).
- Repository filtering.
- Dependency file analysis.
- README analysis.
- GitHub evidence generation.

Tests:

- Connect public username.
- Disconnect GitHub removes token but retains evidence.
- Sync mocked repositories.
- Poll sync status returns analyzed/skipped/failed/excluded counts.
- Skip unchanged repository.
- Detect Spring Boot from Gradle.
- Detect Docker from Dockerfile.

## 5. Milestone 4: Job Model and Search

Goal:

Store normalized jobs and search them.

Deliverables:

- RawJob collection.
- Job aggregate.
- Job search API.
- Job detail API.
- Cursor pagination.
- Basic indexes.

Tests:

- Search by keyword.
- Filter by country.
- Filter by employment type.
- Cursor pagination stable ordering.

## 6. Milestone 5: Job Collectors

Goal:

Collect real job data.

Deliverables:

- Collector interface.
- Greenhouse collector.
- Lever collector.
- Ashby collector (conditional on `ASHBY_API_KEY` being available; see `docs/specs/14_Job_Source_API_And_Web_Collection_Spec.md` section 6).
- Saramin collector (conditional on `SARAMIN_ACCESS_KEY` being available; see `docs/specs/14_Job_Source_API_And_Web_Collection_Spec.md` section 7).
- Collection run tracking.
- Raw job upsert.
- Content hash detection.

Tests:

- Upsert duplicate raw job.
- Mark partial success.
- Continue after single payload failure.
- Skip Ashby collector gracefully when API key is absent.
- Skip Saramin collector gracefully when API key is absent.

## 7. Milestone 6: Job Normalization

Goal:

Convert raw jobs into normalized jobs.

Deliverables:

- JobNormalizer domain service.
- AI normalization adapter.
- Role taxonomy mapping.
- Skill taxonomy mapping.
- Job status management.
- Apply URL extraction.

Tests:

- Normalize backend job.
- Normalize internship job.
- Mark low-confidence job as needs review.
- Preserve source URL.

## 8. Milestone 7: Matching Engine

Goal:

Recommend jobs with explainable scores.

Deliverables:

- Match aggregate.
- MatchCalculator.
- SkillMatchScorer.
- EvidenceMatchScorer.
- PreferenceMatchScorer.
- Match explanation builder.
- Recommended jobs API (`GET /api/v1/matches`).
- Per-job match detail API (`GET /api/v1/matches/jobs/{jobId}`).

Tests:

- Exact skill match high score.
- Missing required skill penalty.
- Strong GitHub evidence improves score.
- Preference mismatch lowers score.
- Stale match on graph version change.

## 9. Milestone 8: Advisor Dashboard

Goal:

Turn match and market data into guidance.

Deliverables:

- AdvisorReport aggregate.
- Advisor dashboard API (`GET /api/v1/advisor/dashboard`).
- Advisor report list API (`GET /api/v1/advisor/reports`).
- Advisor report trigger API (`POST /api/v1/advisor/reports` — async generation).
- Advisor report detail API (`GET /api/v1/advisor/reports/{reportId}`).
- Skill gap analyzer.
- Market insight query.
- Advisor generation adapter.
- Dashboard cache.

Tests:

- Incomplete graph guidance.
- Ready graph summary.
- Missing skill recommendation.
- Cached dashboard behavior.

## 10. Milestone 9: Apply Link and Tracking

Goal:

Connect recommendations to real applications.

Deliverables:

- Apply click API (`POST /api/v1/jobs/{jobId}/apply-click`).
- Saved jobs (`POST /api/v1/jobs/{jobId}/save`, `DELETE /api/v1/jobs/{jobId}/save`, `GET /api/v1/jobs/saved`).
- Notification list API (`GET /api/v1/notifications`).
- Notification mark-read API (`PATCH /api/v1/notifications/{notificationId}/read`).
- Basic apply event analytics.
- Job detail CTA state.

Tests:

- Apply click recorded.
- Missing apply URL disables CTA.
- Saved job appears in saved list.

## 11. Milestone 10: Production Hardening

Goal:

Make the MVP reliable enough to demo and iterate.

Deliverables:

- Rate limit handling.
- Queue retry policy.
- Observability dashboards.
- Admin collection run API (`POST /internal/api/v1/collectors/jobs/run`).
- Data cleanup jobs.
- Security review.

Tests:

- Retry transient collector failure.
- Retry AI invalid JSON once.
- Do not log sensitive fields.

## 12. Suggested Issue Breakdown

### Foundation

- Create Spring Boot project.
- Add common response wrapper.
- Add global exception handler.
- Add error codes.
- Add cursor pagination model.
- Configure MongoDB.
- Configure Redis.
- Add Testcontainers.

### Candidate

- Implement Candidate aggregate.
- Implement Resume document.
- Implement resume upload API.
- Implement resume set-active API.
- Implement file storage adapter.
- Implement resume analysis queue.

### AI

- Add AI provider abstraction.
- Implement resume extraction prompt.
- Add schema validation.
- Add skill taxonomy mapper.

### GitHub

- Implement GitHub profile model.
- Implement OAuth connect.
- Implement GitHub disconnect.
- Implement public username mode.
- Implement repository sync.
- Implement sync status poll API.
- Implement dependency file analyzer.

### Job

- Implement RawJob model.
- Implement Job model.
- Implement job search API.
- Implement Greenhouse collector.
- Implement Lever collector.
- Implement Ashby collector (conditional).
- Implement Saramin collector (conditional).
- Implement job normalizer.

### Matching

- Implement Match aggregate.
- Implement skill scorer.
- Implement evidence scorer.
- Implement preference scorer.
- Implement recommended jobs API.

### Advisor

- Implement AdvisorReport model.
- Implement dashboard query.
- Implement advisor report list API.
- Implement skill gap analyzer.
- Implement advisor text generator.

## 13. MVP Exit Criteria

MVP is complete when ALL of the following pass:

**Auth & User:**
- A user can sign up, log in, reissue token, and log out.
- JWT is validated on every protected route.

**Resume:**
- A user can upload a PDF resume.
- The system extracts text and creates a structured Candidate Graph.
- Analysis failure is recorded without losing previous graph state.

**GitHub:**
- A user can connect GitHub (OAuth mode and public username mode).
- The system syncs repositories and adds evidence to Candidate Graph.

**Jobs:**
- The system collects jobs from at least two real sources (Greenhouse + Lever at minimum; Ashby and Saramin are conditional on API key availability).
- Jobs are normalized via AI + taxonomy.
- A user can search jobs with at least keyword, country, and employment type filters.

**Matching:**
- The system calculates match scores for each candidate-job pair.
- Each recommendation shows matched and missing skills with explanation.
- Strong matches (score > 70) trigger a notification (`StrongMatchFoundEvent`).

**Advisor:**
- The advisor dashboard displays summary, skill gaps, and next actions.
- AI failure falls back to rule-based summary.

**Quality gate:**
- All domain unit tests pass.
- All API integration tests pass.
- No PII in log output (verified by log scrub test).
- `DataInitializer` seeds taxonomy successfully on cold start.

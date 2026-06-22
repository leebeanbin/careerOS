# CareerOS Runtime Flow and Sequence Specification v1.0

## 1. Resume Upload to Advisor Ready

```text
User
  -> ResumeController.upload()
  -> ResumeService.uploadResume()
  -> FileStorage.store()
  -> ResumeRepository.save(UPLOADED)
  -> publish ResumeUploadedEvent
  -> ResumeEventListener(after commit)
  -> enqueue resume-analysis
  -> ResumeAnalysisWorker
  -> ResumeAnalysisService.analyze()
  -> PdfTextExtractor.extract()
  -> AiResumeExtractor.extract()
  -> ResumeAnalysisValidator.validate()
  -> ResumeRepository.save(ANALYZED)
  -> publish ResumeAnalyzedEvent
  -> CandidateEventListener
  -> CandidateGraphBuilder.rebuild()
  -> CandidateGraphRepository.save(active graph)
  -> publish CandidateGraphUpdatedEvent
  -> MatchEventListener
  -> enqueue match-recalculation
  -> AdvisorEventListener
  -> invalidate advisor cache
```

Failure behavior:

- File storage failure returns API error.
- Text extraction failure marks resume `FAILED`.
- AI invalid response retries once.
- Final failure does not update active Candidate Graph.

## 2. GitHub Sync to Candidate Graph Update

```text
User
  -> GithubController.sync()
  -> GithubService.sync(userId)
  -> GithubSyncStatusRepository.save(status=QUEUED) -> returns syncId
  -> enqueue GithubSyncMessage(traceId, userId, syncId) to queue:github-sync
  -> return { syncId, status: "QUEUED" }

[async: GithubSyncWorker]
  -> GithubSyncStatusRepository.update(status=IN_PROGRESS)
  -> GithubClient.listRepositories()
  -> RepositoryFilter.filter()
  -> for each repo: GithubAnalysisService.analyzeRepository()
       -> DependencyAnalyzer
       -> DockerAnalyzer
       -> WorkflowAnalyzer
       -> ReadmeAnalyzer
       -> AiGithubEvidenceExtractor (if needed)
       -> GithubRepositoryAnalysisRepository.save()
  -> GithubSyncStatusRepository.update(status=COMPLETED, counts)
  -> publish GithubSyncedEvent
  -> CandidateGraphBuilder.rebuild()
  -> CandidateGraphUpdatedEvent
```

Failure behavior:

- Rate limit on GitHub API marks sync `FAILED` with `errorMessage = "RATE_LIMIT_EXCEEDED"` (no SYNC_DELAYED status — only QUEUED, IN_PROGRESS, COMPLETED, FAILED are valid).
- Single repository failure increments `failedCount` without failing full sync.
- Sync response includes analyzed, skipped, failed, excluded counts.
- Client polls `GET /api/v1/github/sync/{syncId}` to check status.

## 3. Job Collection to Search

```text
JobCollectionScheduler
  -> JobCollectionService.run(source)
  -> DistributedLock(lock:collector:{source})
  -> collector.supports(source)
  -> collector.collect() returns CollectionResult
  -> for each RawJobPayload: RawJobRepository.upsert()
  -> publish RawJobCollectedEvent (only if created or updated)
  -> JobEventListener
  -> enqueue JobNormalizationMessage to queue:job-normalization
  -> JobNormalizationWorker
  -> JobNormalizer.normalize()
  -> AiJobNormalizer if needed
  -> JobRepository.upsert()
  -> publish JobNormalizedEvent
  -> JobEventListener (AFTER_COMMIT): enqueue MatchRecalculationMessage for each relevant candidate
  -> Search index updated by MongoDB/Atlas
```

Failure behavior:

- Source failure creates `CollectionRun(status=FAILED)`.
- Partial payload failure creates `PARTIAL_SUCCESS`.
- Low confidence normalization creates `Job(status=NEEDS_REVIEW)`.

## 4. Match Recalculation

```text
CandidateGraphUpdatedEvent or JobNormalizedEvent
  -> MatchEventListener (AFTER_COMMIT)
  -> select candidate-job pairs:
       if CandidateGraphUpdated: find active jobs matching candidate's broad skill+role filters
       if JobNormalized: find candidates whose preferences broadly match the new job
  -> enqueue MatchRecalculationMessage chunks to queue:match-recalculation
  -> MatchRecalculationWorker
  -> MatchCalculator.calculate()
  -> MatchRepository.upsert()
  -> publish MatchCalculatedEvent
  -> StrongMatchFoundEvent when score > 70
  -> NotificationEventListener: create Notification(type=STRONG_MATCH_FOUND)
```

Rules:

- Existing matches with old Candidate Graph version become `STALE`.
- Recalculation is chunked.
- Calculator version is stored.

## 5. Advisor Dashboard

```text
User
  -> AdvisorController.dashboard()
  -> AdvisorService.getDashboard()
  -> check cache
  -> if cache hit return
  -> load active Candidate Graph (missing → return setupRequired)
  -> load top matches
  -> load market stats
  -> SkillGapAnalyzer.analyze()
  -> AdvisorReportRepository.findLatestCompletedByUserId()
  -> if report exists: build DashboardResponse from last report + live match counts
  -> if no report:     RuleBasedAdvisorFallback.fallback() → build DashboardResponse
  -> cache dashboard
  -> return
```

Note: `AdvisorReportGenerator.generate()` is NOT called here. Inline generation would persist
an `AdvisorReport` and fire `AdvisorReportGeneratedEvent` → `WEEKLY_REPORT_READY` notification
on every cache miss. Full async report generation is only triggered via `POST /advisor/reports`
(see §12 below).

Failure behavior:

- Candidate Graph missing returns setup guidance.
- No completed report falls back to rule-based summary (no AI call, no DB write).
- Cache failure does not fail request.

## 6. Apply Link Click

```text
User
  -> JobController.applyClick(jobId)
  -> JobService.recordApplyClick()
  -> JobRepository.getByIdOrThrow()
  -> validate applyUrl exists
  -> ApplyClickRepository.save()
  -> publish ApplyClickedEvent
  -> AuditEventListener records activity
  -> return applyUrl
```

## 7. Job Expiry Flow

```text
JobExpiryScheduler (daily cron)
  -> JobService.expireStaleJobs()
  -> for each source: check jobs missing from last N runs → mark EXPIRED
  -> for each job with closeDate < now → mark EXPIRED
  -> Job.markExpired() → save
  -> publish JobExpiredEvent
  -> JobEventListener (AFTER_COMMIT):
       -> invalidate job search cache (if any)
       -> enqueue MatchRecalculationMessage for active matches on this job
  -> MatchRecalculationWorker: mark existing Match(jobId) as STALE
```

## 8. Save Job Flow

```text
POST /api/v1/jobs/{jobId}/save
  -> JobService.saveJob(userId, jobId)
  -> JobRepository.getByIdOrThrow(jobId)
  -> SavedJobRepository.save(SavedJob(userId, jobId))
  -> publish JobSavedEvent(userId, jobId)
  -> return savedAt timestamp

DELETE /api/v1/jobs/{jobId}/save
  -> JobService.unsaveJob(userId, jobId)
  -> SavedJobRepository.delete(userId, jobId)
  -> publish JobUnsavedEvent(userId, jobId)
```

Idempotent: saving the same job twice returns the existing record without error.

## 9. Notification Delivery Flow

```text
StrongMatchFoundEvent
  -> NotificationEventListener (AFTER_COMMIT)
  -> NotificationService.createNotification(userId, STRONG_MATCH_FOUND, jobId)
  -> save Notification(userId, type, read=false)

AdvisorReportGeneratedEvent
  -> NotificationEventListener (AFTER_COMMIT)
  -> NotificationService.createNotification(userId, WEEKLY_REPORT_READY)

ResumeAnalysisFailedEvent
  -> NotificationEventListener (AFTER_COMMIT)
  -> NotificationService.createNotification(userId, RESUME_ANALYSIS_FAILED)

GithubSyncFailedEvent
  -> NotificationEventListener (AFTER_COMMIT)
  -> NotificationService.createNotification(userId, GITHUB_SYNC_FAILED)
```

MVP: in-app only (store in MongoDB). Push/email added in later phase.

## 10. GitHub Connect Flow

CareerOS supports two connection modes via `POST /api/v1/github/connect` (see spec 10 §4):

### Mode A: OAuth code exchange (server-side)

```text
User
  -> UI calls GET /api/v1/github/oauth/authorize   (optional redirect helper)
  -> Browser redirects to GitHub authorization URL (built by server with state param)
  -> User grants consent
  -> GitHub redirects to /api/v1/github/oauth/callback?code=XXX&state=YYY
  -> GithubOAuthController.callback()
  -> validate state param (CSRF — stored in Redis or signed cookie)
  -> forward internally as: POST /api/v1/github/connect { mode: "OAUTH", code: "XXX" }
  -> GithubService.connectByOAuth(userId, code)
       -> GithubClient.exchangeCodeForToken(code)
       -> GithubClient.fetchUserProfile(token)
       -> encrypt token with AES-256 key (inline in GithubServiceImpl)
       -> GithubProfileRepository.save(encryptedToken, connectedByOAuth=true)
       -> publish GithubConnectedEvent
  -> return GithubDto.ConnectResponse
```

### Mode B: Public username (no token)

```text
User
  -> POST /api/v1/github/connect { mode: "PUBLIC_USERNAME", username: "octocat" }
  -> GithubService.connectByUsername(userId, username)
       -> GithubProfileRepository.save(encryptedToken=null, connectedByOAuth=false)
       -> publish GithubConnectedEvent
  -> return GithubDto.ConnectResponse
```

Failure behavior:

- State mismatch (CSRF) returns 400 and logs security warning.
- Token exchange failure returns 502 with structured error.
- Encrypted token stored at rest; plaintext never persisted to any store.

## 11. Token Reissue Flow

```text
Client (cookie: refreshToken)
  -> POST /api/v1/auth/reissue
  -> AuthController.reissue()
  -> extract refreshToken from HttpOnly cookie named "refreshToken"
  -> AuthService.reissue(refreshToken)
  -> RedisTokenRepository.isRefreshTokenValid(userId, refreshToken)
  -> if invalid or expired: throw DomainException(UNAUTHORIZED)
  -> generate new accessToken (JWT, HS256, 1h)
  -> generate new refreshToken (UUID, rotate)
  -> RedisTokenRepository.saveAccessToken(userId, newAccessToken)
  -> RedisTokenRepository.saveRefreshToken(userId, newRefreshToken)
  -> set new HttpOnly cookie (refreshToken=newRefreshToken; Secure; SameSite=Strict)
  -> return { accessToken: newAccessToken }
```

Failure behavior:

- Expired or missing refresh token returns 401 `UNAUTHORIZED (E002)`.
- Replay attack (token already rotated) returns 401 and logs security event.
- Refresh token is always rotated; one-time-use semantics.

## 12. Advisor Report Polling Flow

```text
Client
  -> POST /api/v1/advisor/reports (trigger generation)
  -> AdvisorController.generateReport()
  -> AdvisorService.generateReport(userId)
  -> create AdvisorReport(status=QUEUED)
  -> publish AdvisorReportRequestedEvent
  -> return { reportId }

[async]
  -> AdvisorEventListener
  -> AdvisorReportGenerator.generate()
  -> AdvisorReport.status = COMPLETED (or FAILED)
  -> AdvisorReportRepository.save()
  -> publish AdvisorReportGeneratedEvent

[client polling]
  -> GET /api/v1/advisor/reports/{reportId}
  -> AdvisorController.getReportDetail(reportId)
  -> AdvisorService.getReportDetail(reportId, userId)
  -> return AdvisorReport with current status
  -> client polls until status = COMPLETED or FAILED (recommended interval: 3 s, max 10 attempts)
```

Failure behavior:

- `FAILED` status returned to client with `failureReason` field.
- Client should not retry polling indefinitely; show error after max attempts.
- If Candidate Graph is not ready, `generateReport` returns 409 with setup guidance.

## 13. Staleness Rules

Candidate Graph stale triggers:

- New resume analyzed.
- GitHub evidence changed.
- Preferences changed.
- Skill taxonomy version changed.

Job stale triggers:

- Source content hash changed.
- Job expired.
- Job normalization version changed.

Advisor stale triggers:

- Candidate Graph changed.
- Strong match count changed.
- New apply-now job found.
- Market stats refreshed.

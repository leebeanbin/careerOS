# Job Domain

## Purpose

Represent raw and normalized job postings.

## Ingestion Flow

```text
JobCollectionScheduler triggers JobCollectionService.run(source)
  @DistributedLock(key = 'lock:collector:' + source)
  -> collector.collect(request) returns CollectionResult
  -> for each RawJobPayload:
     -> rawJobRepository.upsert(payload) (dedup by source + sourceJobId)
     -> if created or updated: publish RawJobCollectedEvent

RawJobCollectedEvent (carries rawJobId + source)
  -> JobEventListener (@EventListener)
     -> pushes JobNormalizationMessage to Redis queue:job-normalization

JobNormalizationWorker polls queue:job-normalization
  -> sets RawJob.normalizationStatus = IN_PROGRESS
  -> JobNormalizer.normalize(rawJob)
     -> AI extraction -> schema validation (JobNormalizationValidator)
     -> if all fields pass confidence thresholds: Job(status=ACTIVE)
     -> if low-confidence fields detected: Job(status=NEEDS_REVIEW), normalizationStatus=NEEDS_REVIEW
     -> save Job -> generate embedding -> publish JobNormalizedEvent

JobNormalizedEvent
  -> MatchEventListener: queue match recalculation for relevant candidates
```

## `JobNormalizationStatus` Enum

Defined in `domain/job/entity/JobNormalizationStatus.java`:

```text
PENDING       — collected, not yet sent for normalization
IN_PROGRESS   — normalization worker is running
NORMALIZED    — normalization succeeded; Job document exists
FAILED        — normalization failed after max retries
NEEDS_REVIEW  — AI completed but low-confidence fields detected
```

## `JobNormalizationValidator`

`domain/job/service/JobNormalizationValidator.java` checks the AI output after each normalization:

- Verifies required fields (normalizedTitle, roleCategory, employmentType, remoteType) are present and not UNKNOWN with high uncertainty.
- Checks that each required skill has an evidenceText.
- Checks that `roleConfidence` is above the usable threshold (0.7).

If any check fails the validator marks `normalizationStatus = NEEDS_REVIEW` instead of `NORMALIZED`. Jobs in `NEEDS_REVIEW` are still persisted and searchable but are flagged for human review. Embedding generation is skipped until the status is manually resolved to `NORMALIZED`.

## Deduplication

1. **Source-level**: same `source + sourceJobId` → upsert (update if `contentHash` changed)
2. **Content-level**: same `contentHash` → skip normalization
3. **Cross-source** (later phase): same company + title + location + similar description

## Expiry Rules

- Source provides close date → expire after close date.
- Source no longer returns job for 3 consecutive runs (Greenhouse / Lever / Ashby) → mark `EXPIRED`.
- Source returns 404 for source URL → mark `EXPIRED`.
- No freshness signal (unknown source) → expire after 45 days.
- Saramin: use close date when provided; otherwise fall back to the 45-day rule.

### Consecutive-missing-run tracking

Each `Job` document carries `lastSeenRunId` and `consecutiveMissingRuns`. After each collector run `JobCollectionServiceImpl`:

1. Updates `lastSeenRunId` for every job that appeared in the current fetch.
2. Increments `consecutiveMissingRuns` for every active job **not** seen in the run.
3. Once `consecutiveMissingRuns >= threshold`, sets `status = EXPIRED` and publishes `JobExpiredEvent`.

### `JobExpiredEvent` downstream effects

```text
JobExpiredEvent
  -> Atlas Search index entry removed (job excluded from keyword results)
  -> Vector index entry removed (job excluded from semantic search)
  -> MatchEventListener: marks existing Match documents for this job as STALE
```

Match staleness means the match record is retained for history but excluded from the candidate's active match feed until a replacement job is matched.

## Normalized Fields

- Title
- Company
- Source
- Source URL
- Apply URL
- Role category
- Country
- Remote type
- Employment type
- Experience level
- Required skills
- Preferred skills
- Embedding

## SavedJob Feature

Candidates can save (bookmark) any active job. The feature is idempotent: saving an already-saved job is a no-op, and unsaving a job that was not saved is a no-op.

Key behaviors:

- Stored in `saved_jobs` collection (userId + jobId, unique compound index).
- Save and unsave are separate explicit actions — there is no toggle endpoint.
- `GET /api/v1/candidates/me/saved-jobs` returns a paginated list sorted by `savedAt` desc.
- When a job expires the saved record is retained but the job is surfaced as expired in the saved list.

## Search: Atlas Search vs Vector Search

| Mode | Technology | When used |
|---|---|---|
| Keyword search | MongoDB Atlas Search | User types a query string — title, description, company, skills matched by text relevance |
| Semantic search | Atlas Vector Search (embedding cosine similarity) | Candidate-to-job matching, "similar jobs" discovery, search with no keyword or vague intent |
| Filter-only search | MongoDB standard query | Structured filter (country, remote type, experience level) with no text or semantic component |

Atlas Search is used first for keyword relevance; vector search supplements it for semantic ranking and match scoring. Both indexes are defined in `docs/specs/11_Database_Index_And_Migration_Spec.md` section 2.

## Rules

- Raw payload is preserved.
- Source URL is required.
- Apply URL is optional.
- Jobs without apply URL are searchable but cannot show Apply CTA.
- Job normalization is idempotent by content hash.

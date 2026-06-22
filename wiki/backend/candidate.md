# Candidate Domain

## Purpose

Candidate Graph is the compiled representation of the user's career profile.

## Inputs

- Resume analysis.
- GitHub evidence.
- User preferences.
- Later: portfolio, blog, LinkedIn.

## Candidate Graph Sections

```text
Skills
Projects
Experiences
Education
Evidence
Role fit
Preferences
Embedding
```

## Graph Rebuild Triggers

`CandidateGraphBuilder.rebuild(userId)` is called when:

1. Resume analysis succeeds → `ResumeAnalyzedEvent` → `CandidateEventListener`
2. GitHub sync completes → `GithubSyncedEvent` → `CandidateEventListener`
3. User updates preferences → `CandidatePreference` saved → `CandidateGraphBuilder.rebuild()` called synchronously in `updatePreferences()` → save new graph → publish `CandidateGraphUpdatedEvent`
4. Taxonomy version changes → batch job triggers rebuild for all candidates

After rebuild:
```text
CandidateGraphUpdatedEvent
  -> MatchEventListener @TransactionalEventListener(AFTER_COMMIT):
       RedisMatchCacheRepository.invalidate(userId)   ← NEVER inside @Transactional
       enqueue MatchRecalculationMessage
  -> AdvisorCacheEventListener @TransactionalEventListener(AFTER_COMMIT):
       RedisAdvisorCacheRepository.invalidate(userId)
```

> **Rule:** Cache invalidation must happen in `@TransactionalEventListener(AFTER_COMMIT)` listeners,
> never directly in the service method. See `wiki/conventions.md` Redis section.

## Aggregate Invariants

- `rebuildGraph` must only accept a graph built from validated sources (no failed/partial analyses).
- `markResumeAnalyzed` must verify the resume `userId` matches the candidate's `userId`.
- `syncGithubEvidence` must reject evidence without a valid repository reference.
- A candidate can have only one **active** graph version; new version bumps `activeGraphVersion`.

## Rules

- Candidate Graph is versioned (`version` increments monotonically).
- Only successful source analyses can update the active graph.
- Evidence must reference source.
- Skills have confidence (0–1) and evidence strength (STRONG / MODERATE / WEAK).
- Match records become stale when graph version changes.
- `CandidatePreference.defaultPreference()` returns empty lists (= no filter, all accepted).

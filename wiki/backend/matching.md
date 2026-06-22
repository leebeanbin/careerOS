# Matching Domain

## Purpose

Calculate explainable candidate-job fit.

## Score Formula v1

```text
Skill Match        45%
Evidence Match     25%
Role Fit           15%
Preference Fit     10%
Freshness           5%
```

## Staleness Mechanism

A match becomes `STALE` when:
- `candidateGraph.version` changes → `CandidateGraphUpdatedEvent` → `MatchEventListener` marks all matches for this candidate as STALE and enqueues recalculation
- `job.contentHash` changes → `JobNormalizedEvent` → `MatchEventListener` marks all matches for this job as STALE and enqueues recalculation

Stale matches still return the old score until recalculation completes. Clients see a `stale: true` flag in the response.

## Redis Cache (`RedisMatchCacheRepository`)

```text
key:   match:user:{userId}:top
TTL:   30 minutes
value: List<MatchDto.ListItem> (top N matches by score)
invalidation: on MatchCalculatedEvent (AFTER_COMMIT) if score changed significantly
```

Do not call `RedisMatchCacheRepository.invalidate()` inside a `@Transactional` method — only in event listeners.

## `MatchExplanationBuilder`

`MatchExplanationBuilder` is a domain service that assembles human-readable explanation from:
- Score breakdown (SkillScore, EvidenceScore, RoleScore, PreferenceScore, FreshnessScore)
- Matched skills (candidate has skill, job requires it)
- Missing skills (job requires, candidate lacks or has low confidence)
- Evidence references (which repo / resume section proved each skill)
- Preference fit/mismatch (country, remote, employment type)

The builder generates a deterministic template explanation. An optional AI call (`MatchExplanation` use case) enhances it with natural language. If AI fails, the deterministic template is used as fallback.

## StrongMatchFoundEvent

Threshold: `score > 70`. This is the same threshold that sets `Match.status = STRONG_MATCH` (spec 02 §15).

```text
MatchCalculator.calculate() → score > 70
  → save Match (status = STRONG_MATCH)
  → publish StrongMatchFoundEvent(userId, matchId, score)
  → NotificationEventListener (AFTER_COMMIT)
     → NotificationService.createNotification(userId, STRONG_MATCH_FOUND)
```

## Rules

- Score is deterministic.
- AI can explain, not calculate the source-of-truth score.
- Required skills weigh more than preferred skills.
- GitHub dependency evidence is stronger than resume keyword evidence.
- Match is stale when Candidate Graph version or Job content changes (see staleness mechanism above).

## Explanation Inputs

- Matched skills.
- Missing skills.
- Evidence references.
- Preference mismatch.
- Score breakdown.

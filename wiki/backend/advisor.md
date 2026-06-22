# Advisor Domain

## Purpose

Present CareerOS as a personal career consultant — practical, evidence-based, not generic.

## Inputs

- Candidate Graph (must be active and ready).
- Top matches (from MatchRepository).
- Skill gaps (from SkillGapAnalyzer).
- Market statistics (from MarketStatsService).

## Outputs

- Dashboard summary.
- Recommended jobs.
- Apply-now list.
- Missing skills with priority.
- Next actions.

---

## AdvisorReport Aggregate Flow

Generation is always asynchronous. The API endpoint returns immediately; the report is delivered via event.

```text
1. Trigger
   └── POST /api/advisor/report  (manual refresh)
       OR CandidateGraphUpdatedEvent (automated)
       OR MatchCalculatedEvent when strong-match count changes (automated)

2. Enqueue
   └── AdvisorReportRequestMessage → advisor-report queue
       (message carries traceId, userId, triggerReason)

3. Worker (AdvisorReportWorker)
   └── Consumes message, restores MDC from message.traceId / message.userId

4. Generate
   ├── Load inputs: CandidateGraph, top matches, SkillGapResult, MarketStats
   ├── Call AI (gpt-4o) via AdvisorAiAdapter — structured output schema enforced
   ├── On AI success → assemble AdvisorReport aggregate, persist
   └── On AI failure → delegate to RuleBasedAdvisorFallback (see Fallback section)

5. Persist & Event
   └── AdvisorReportRepository.save(report)
       → publish AdvisorReportGeneratedEvent (AFTER_COMMIT)
```

Advisor report generation must not block the API request — it is always async.

---

## AI Model and Failure Handling

| Attribute | Value |
|---|---|
| Model | `gpt-4o` |
| Use case label | `ADVISOR_REPORT` |
| Output format | Structured JSON (schema validated before domain assembly) |
| Timeout | Configurable via `app.ai.advisor.timeout-ms` (default 30 s) |
| Failure types handled | `TIMEOUT`, `RATE_LIMIT`, `INVALID_JSON`, `SCHEMA_VALIDATION_FAILED` |

On any AI failure:
1. Log at ERROR with `useCase=ADVISOR_REPORT`, `model=gpt-4o`, `failureType`, `traceId`.
2. Record `AiCallHistory` with `result=FAILED`.
3. Increment `careeros.ai.call.total{useCase=ADVISOR_REPORT, result=failed}`.
4. Delegate immediately to `RuleBasedAdvisorFallback` — do not surface an error state to the user.

---

## RuleBasedAdvisorFallback

`RuleBasedAdvisorFallback` produces a deterministic, conservative report when AI is unavailable.

### Fallback Rules

| Output field | Rule |
|---|---|
| `headline` | Primary role category from `CandidateGraph.primaryRole` |
| `summary` | Fixed template: "Based on your profile, here are your next recommended actions." |
| `recommendedJobs` | Top 5 matches by score from `MatchRepository` (no AI narrative) |
| `applyNowList` | Matches with `score > 70` and `job.applyUrl != null` |
| `missingSkills` | `SkillGapResult.topPriority()` — ordered by priority, at most 5 items |
| `nextActions` | Top 3 missing skills → each becomes `NextAction(priority=HIGH, type=SKILL_GAP)` |
| `reportType` | `RULE_BASED` (visible to client, so UI can show "simplified view" badge) |

### Invariants

- Never invent skills the candidate does not have.
- Never invent job openings not present in the match list.
- Do not include acceptance probability estimates.
- Do not include market narrative that requires live data if `MarketStats` are unavailable.

The fallback path must record `careeros.advisor.generation.total{type=rule_based}` to distinguish it from AI-generated reports in dashboards.

---

## Cache Policy (`RedisAdvisorCacheRepository`)

Advisor dashboard is cached in `RedisAdvisorCacheRepository`.

```text
key:   advisor:user:{userId}:dashboard
TTL:   1 hour
value: serialised AdvisorDashboardDto (JSON)
```

Cache is **read** on every `GET /api/advisor/dashboard` call before any generation is triggered.

Cache is **written** after `AdvisorReportGeneratedEvent` is processed by `AdvisorCacheEventListener`.

Cache is **invalidated** on:
- `CandidateGraphUpdatedEvent` — candidate profile changed
- `MatchCalculatedEvent` when strong-match count changes — report content likely outdated
- Manual refresh request — user explicitly requested fresh data

Cache failure policy:
- A Redis read failure must not fail the request — fall through to loading the last completed AdvisorReport from DB (no inline AI generation; use rule-based fallback if no DB report exists).
- A Redis write failure must be logged at WARN and swallowed — the report is still valid.
- Cache hit increments `careeros.advisor.cache.hit.total`; miss increments `careeros.advisor.cache.miss.total`.

---

## AdvisorReportGeneratedEvent → Notification Chain

```text
AdvisorReportWorker.generate()
  → AdvisorReportRepository.save(report)
  → publish AdvisorReportGeneratedEvent(userId, reportId, reportType, triggerReason, applyNowCount)  [AFTER_COMMIT]
        │
        ├── AdvisorEventListener
        │     └── RedisAdvisorCacheRepository.invalidate(userId)
        │
        └── NotificationEventListener
              ├── NotificationService.createNotification(userId, ADVISOR_REPORT_READY, ...)
              └── if applyNowCount > 0:
                    NotificationService.createNotification(userId, NEW_APPLY_NOW_RECOMMENDATION, ...)
```

`NotificationEventListener` catches and logs all exceptions — a notification failure must not roll back the persisted report.

If `reportType = RULE_BASED`, the notification payload includes `"simplified": true` so the client can render an appropriate message (e.g., "Your career summary is ready (simplified view)").

---

## List Reports Endpoint

```text
GET /api/v1/advisor/reports
  -> load paginated AdvisorReport list for userId, ordered by createdAt DESC
  -> return AdvisorReportListDto {
       reports: [{ reportId, reportType, createdAt, stale }],
       page, size, totalElements
     }
```

- `reportType` is either `AI` or `RULE_BASED`.
- `stale` is `true` when the report's `createdAt` predates the most recent `CandidateGraphUpdatedEvent` or `MatchCalculatedEvent` for the user.
- Reports are never deleted; the list accumulates over time to support history review.
- Default page size: 10. Maximum page size: 50.

## Staleness

Advisor report is stale when:
- Candidate Graph version changed.
- New strong match appeared.
- Market stats refreshed.
- User manually requests refresh.

Stale reports are not deleted — they remain visible until the new report is generated. Clients receive a `stale: true` flag in `AdvisorDashboardDto` when the cached report predates the last `CandidateGraphUpdatedEvent` or `MatchCalculatedEvent`.

---

## Rules

- Never invent candidate skills.
- Never invent job openings.
- Do not promise acceptance probability.
- Always cite evidence or match data.
- Use rule-based fallback when AI fails, not an error state.
- Advisor report generation must not block the API request — generate async if slow.
- AI calls must use structured output schema and validate before domain assembly.
- `reportType` must always be set (`AI` or `RULE_BASED`) and persisted.

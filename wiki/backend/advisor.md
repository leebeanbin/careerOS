# Advisor Domain

## 도메인 책임

개인 커리어 컨설턴트로서 CandidateGraph + 매칭 데이터 기반 주간 리포트 생성.  
AI(gpt-4o) 우선, 실패 시 rule-based fallback 자동 전환.

---

## API 표면

| Method | Endpoint | 응답코드 | 설명 |
|--------|----------|---------|------|
| POST | `/api/v1/advisor/report` | **202** | 리포트 생성 요청 (비동기). Body optional: `{reason}` |
| GET | `/api/v1/advisor/dashboard` | 200 | 최신 리포트 대시보드 (Redis 캐시 우선) |
| GET | `/api/v1/advisor/reports` | 200 | 리포트 이력 목록. Query: `cursor, size(default=10, max=50)` |
| GET | `/api/v1/advisor/reports/{reportId}` | 200 | 리포트 상세 (소유권 검증) |

---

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

---

## 운영 주의사항

### A. 동시성 / 분산 환경

| 시나리오 | 위험도 | 현황 | 대응 |
|----------|--------|------|------|
| 동시 triggerReport (manual + weekly 동시) | 중간 | 두 AdvisorReport 문서 생성 → 두 번 큐잉 → 두 번 생성 | triggerReport 시 GENERATING 상태 리포트 존재 확인 후 거부 고려 |
| WeeklyReportScheduler 중첩 실행 | 낮음 | `cron` = 고정 시각, 중첩 발생 안 함 ✅ | @Scheduled(cron) 특성상 동일 시각 2회 실행 없음 |
| 대규모 사용자 주간 스케줄 | 중간 | `findAllReadyUserIds()` → 전체 로드 후 순차 triggerReport | 사용자 수 증가 시 OOM + 스케줄러 실행 시간 초과 가능 |

### B. DB / 쿼리 성능

| 쿼리 | 인덱스 | 비고 |
|------|--------|------|
| `findLatestByUserId` | `{userId, createdAt DESC}` index 필요 ⚠️ | 대시보드 캐시 미스 시 사용 |
| `findByUserIdCursor` | `{userId, _id DESC}` index 권장 ⚠️ | 커서 페이지네이션 |
| `findAllReadyUserIds` | CandidateGraph 상태 기반 — index 필요 | 주간 스케줄러 전체 스캔 |

### C. 외부 의존성 장애 격리

| 의존성 | 장애 시 동작 | 격리 |
|--------|------------|------|
| AI (gpt-4o) | 실패 → RuleBasedAdvisorFallback 자동 전환 | ✅ tryGenerate + fallback.populate |
| Redis 캐시 | 읽기 실패 → DB 직접 조회 폴백 | ✅ |
| Redis 큐 | enqueue 실패 → log.error, 리포트 생성 안됨 | ⚠️ DLQ 없음 |

### D. 큐 / 비동기 처리

- **AdvisorReportWorker**: fixedDelay 기반 소비 (주기 확인 필요)
- **WeeklyReportScheduler**: `cron 0 0 0 * * MON` — 전체 사용자 순차 triggerReport. 사용자 1000명이면 1000번 Redis 큐 enqueue.
- **DLQ 없음**: AI 실패 → rule-based 폴백으로 처리되므로 nack 발생 낮음. 단, DB/인프라 오류 시 nack.

### E. 메모리 / 스레드

- `findAllReadyUserIds()`: 전체 사용자 ID 목록 메모리 로드 ⚠️ — 사용자 수 증가 시 OOM 위험
- 순차 처리(for loop): 사용자 수 비례 스케줄러 실행 시간 — 스레드 블록 주의

### F. 보안 / 데이터 무결성

| 항목 | 상태 |
|------|------|
| 소유권 검증 | `report.assertOwnership(userId)` — getReport ✅ |
| AI 구조화 출력 검증 | 스키마 검증 후 도메인 조립 ✅ |
| reportType 기록 | `AI` 또는 `RULE_BASED` 항상 저장 ✅ |

---

## 테스트 커버리지 매트릭스

| 테스트 클래스 | 유형 | 커버 시나리오 |
|--------------|------|--------------|
| `AdvisorControllerTest` | WebMvcTest | triggerReport 202, triggerReport 바디 없음, getDashboard 200, getDashboard 리포트 없음 null, listReports 200, getReport 200, getReport 없음 404, getReport 타인 403 |
| `AdvisorServiceTest` | Unit | triggerReport 큐잉, getDashboard 캐시 히트/미스, generateReport AI 성공, generateReport AI 실패→폴백, generateReport 그래프 없음 |
| `SkillGapAnalyzerTest` | Unit | 우선순위 계산, 스킬 갭 정렬 |
| `WeeklyReportSchedulerTest` | Unit | 스케줄 실행 → triggerReport 호출 검증 |

### 커버리지 갭

| 누락 시나리오 | 우선순위 |
|--------------|---------|
| AdvisorReportWorker (nack, 파싱 실패) | 중 |
| RuleBasedAdvisorFallback 단위 테스트 | 중 |
| WeeklyReportScheduler 대규모 사용자 배치 처리 | 낮음 |
| AdvisorRepository 통합 테스트 | 낮음 |

---

## 알려진 제약 및 TODO

| # | 제약 | 영향 | 권장 조치 |
|---|------|------|-----------|
| 1 | 동시 triggerReport 중복 생성 가능 | 불필요한 AI 호출 + 사용자 혼란 | GENERATING 상태 리포트 존재 시 거부 로직 |
| 2 | WeeklyScheduler 전체 사용자 한번에 처리 | OOM + 스케줄러 실행 시간 초과 | 커서 기반 배치 처리 + async 분산 큐잉 |
| 3 | `findLatestByUserId` 인덱스 없음 | 캐시 미스 시 컬렉션 스캔 | `{userId: 1, createdAt: -1}` MongoDB index |
| 4 | DLQ 없음 | 인프라 오류 시 리포트 생성 유실 | 재시도 + DLQ 패턴 |

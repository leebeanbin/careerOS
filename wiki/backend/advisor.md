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

## AdvisorReport 생성 플로우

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
   ├── Load inputs: CandidateGraph(스킬 strength+evidenceScore), active Resume analysisResult,
   │                top matches, repoQuality(레포 rubric 평균)
   ├── Call AI via AiStructuredExtractor.generateAdvisorReport — structured output schema enforced
   ├── On AI success → AdvisorReport 조립:
   │     recommendedJobs / missingSkills(GapType 7종) / nextActions
   │     + resumeSuggestions (hallucination check: 프로필에 없는 수치 포함 시 드랍)
   │     + learningRoadmap (2~4주 플랜)
   │     + GapRankerSample 수집 (입력 JSON + gap 라벨 — v2 학습 데이터셋)
   └── On AI failure → delegate to RuleBasedAdvisorFallback (see Fallback section)

5. Persist & Event
   └── AdvisorReportRepository.save(report)
       → publish AdvisorReportGeneratedEvent (AFTER_COMMIT)
```

Advisor report generation must not block the API request — it is always async.

---

## AI 모델 및 실패 처리

| 속성 | 값 |
|---|---|
| 모델 | `gpt-4o` |
| 유스케이스 레이블 | `ADVISOR_REPORT` |
| 출력 형식 | 구조화된 JSON (스키마 검증 후 도메인 조립) |
| 타임아웃 | `app.ai.advisor.timeout-ms` (기본 30초) |
| 처리 실패 유형 | `TIMEOUT`, `RATE_LIMIT`, `INVALID_JSON`, `SCHEMA_VALIDATION_FAILED` |

AI 실패 시:
1. `useCase=ADVISOR_REPORT`, `model=gpt-4o`, `failureType`, `traceId`로 ERROR 로그.
2. `AiCallHistory` result=FAILED 기록.
3. `careeros.ai.call.total{useCase=ADVISOR_REPORT, result=failed}` 메트릭 증가.
4. 즉시 `RuleBasedAdvisorFallback`으로 위임 — 사용자에게 에러 상태 미노출.

---

## RuleBasedAdvisorFallback

AI 불가 시 결정론적·보수적 리포트 생성.

| 출력 필드 | 규칙 |
|---|---|
| `headline` | `CandidateGraph.primaryRole` 역할 카테고리 |
| `summary` | 고정 템플릿: "Based on your profile, here are your next recommended actions." |
| `recommendedJobs` | `MatchRepository` 상위 5개 (AI 내러티브 없음) |
| `applyNowList` | score > 70 && job.applyUrl != null 매칭 |
| `missingSkills` | `SkillGapAnalyzer.analyze()` — GapType 분류 포함, `topPriority()` 최대 5개 |
| `nextActions` | 상위 3개 gap → GapType별 처방 메시지 (EVIDENCE_GAP=GitHub 공개, DEPTH_GAP=구현 증명, MARKET_GAP=우선 학습 등) |
| `resumeSuggestions`/`learningRoadmap` | 미생성 (AI 전용 필드) |
| `reportType` | `RULE_BASED` — 클라이언트 "simplified view" 배지 표시용 |

### GapType 분류 (7종)

| GapType | 의미 | 판정 |
|---|---|---|
| `SKILL_GAP` | 경험 자체 없음 | 누락 스킬 빈도 < 3 |
| `MARKET_GAP` | 다수 공고 요구 | 누락 스킬 빈도 ≥ 3 |
| `EVIDENCE_GAP` | 이력서 주장만, GitHub 증거 없음 | EvidenceSet에 RESUME만 존재 |
| `DEPTH_GAP` | GitHub 언급만, 구현 증거 부족 | GITHUB 증거가 전부 WEAK |
| `EXECUTION_GAP` | 테스트/실행 검증 불가 | GitHub 연결 + `Testing` 스킬 부재 (TestCodeAnalyzer 키) |
| `DOCUMENTATION_GAP` | API 문서 부재 | GitHub 연결 + `API Documentation` 스킬 부재 (StructureAnalyzer 키) |
| `ROLE_FIT_GAP` | 목표 직무-포트폴리오 서사 불일치 | LLM 분류 전용 |

불변 규칙:
- 후보자가 보유하지 않은 스킬 발명 금지.
- match 목록에 없는 채용 공고 발명 금지.
- 합격 확률 추정 포함 금지.
- `MarketStats` 미제공 시 시장 내러티브 포함 금지.

폴백 경로는 `careeros.advisor.generation.total{type=rule_based}` 메트릭으로 AI 생성과 구분.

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

## 리포트 목록 플로우

```
GET /api/v1/advisor/reports
  → userId 기준 AdvisorReport 목록 (createdAt DESC)
  → 응답: { reports: [{reportId, reportType, createdAt, stale}], page, size, totalElements }
```

- `reportType`: `AI` 또는 `RULE_BASED`.
- `stale`: report.createdAt < 최근 CandidateGraphUpdatedEvent 또는 MatchCalculatedEvent 시각이면 `true`.
- 리포트 삭제 없음 — 이력 목록 누적.
- 기본 page size: 10. 최대: 50.

## Staleness (최신성)

리포트가 stale인 조건:
- CandidateGraph 버전 변경 (이력서/GitHub 재분석).
- 새로운 강력 매칭 발생.
- 사용자 수동 refresh 요청.

Stale 리포트는 삭제하지 않음 — 신규 리포트 생성까지 기존 내용 유지. 클라이언트는 `AdvisorDashboardDto.stale=true`로 판별.

---

## 어드바이저 규칙

- 후보자가 보유하지 않은 스킬 발명 금지.
- match 목록에 없는 채용 공고 발명 금지.
- 합격 확률 약속 금지.
- 항상 증거 또는 match 데이터 인용.
- AI 실패 시 에러 상태가 아닌 rule-based 폴백.
- 리포트 생성은 항상 비동기 — API 요청을 블로킹하지 않음.
- AI 호출은 구조화 출력 스키마 + 도메인 조립 전 검증 필수.
- `reportType`(`AI` 또는 `RULE_BASED`)은 항상 설정 후 저장.

---

## 운영 주의사항

### A. 동시성 / 분산 환경

| 시나리오 | 위험도 | 현황 | 대응 |
|----------|--------|------|------|
| 동시 triggerReport (manual + weekly 동시) | 낮음 | GENERATING 상태 리포트 존재 확인 후 409 CONFLICT 거부 ✅ | |
| WeeklyReportScheduler 중첩 실행 | 낮음 | `cron` = 고정 시각, 중첩 발생 안 함 ✅ | @Scheduled(cron) 특성상 동일 시각 2회 실행 없음 |
| 대규모 사용자 주간 스케줄 | 중간 | `findAllReadyUserIds()` → 전체 로드 후 순차 triggerReport | 사용자 수 증가 시 OOM + 스케줄러 실행 시간 초과 가능 |

### B. DB / 쿼리 성능

| 쿼리 | 인덱스 | 비고 |
|------|--------|------|
| `findLatestByUserId` | `{userId, createdAt: -1}` CompoundIndex ✅ | 빠름 |
| `findByUserIdCursor` | `{userId, createdAt: -1}` 동일 인덱스 활용 ✅ | 빠름 |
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
| `RuleBasedAdvisorFallbackTest` | Unit | 매칭 없음 시 빈 추천, primaryRole 헤드라인 반영, 스킬 갭 → NextAction 생성 |
| `AdvisorReportWorkerTest` | Unit | null 메시지 skip, 유효 메시지 생성+ack, 잘못된 JSON nack, 서비스 예외 nack |

### 커버리지 갭

| 누락 시나리오 | 우선순위 |
|--------------|---------|
| WeeklyReportScheduler 대규모 사용자 배치 처리 | 낮음 |
| AdvisorRepository 통합 테스트 | 낮음 |

---

## 알려진 제약 및 TODO

| # | 제약 | 영향 | 권장 조치 |
|---|------|------|-----------|
| 1 | WeeklyScheduler 전체 사용자 한번에 처리 | OOM + 스케줄러 실행 시간 초과 | 커서 기반 배치 처리 + async 분산 큐잉 |
| 2 | DLQ 없음 | 인프라 오류 시 리포트 생성 유실 | 재시도 + DLQ 패턴 |

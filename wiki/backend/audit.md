# Audit Domain

## 도메인 책임

AI 호출 이력(`AiCallHistory`)과 사용자 활동 로그(`ActivityLog`)를 기록.  
Admin 전용 AI 호출 통계 조회 API 제공. 기록 실패는 절대 핵심 서비스에 전파하지 않음.

---

## API 표면

| Method | Endpoint | 응답코드 | 권한 | 설명 |
|--------|----------|---------|------|------|
| GET | `/api/v1/admin/ai-calls` | 200 | ADMIN | AI 호출 이력 (커서 페이지네이션, useCase/success 필터) |
| GET | `/api/v1/admin/ai-calls/stats` | 200 | ADMIN | AI 호출 통계 집계 (총 건수, 성공/실패, 토큰, 평균 응답시간) |

사용자 활동 로그 조회 API 없음 — 내부 감사 목적으로 DB 직접 조회.

---

## 엔티티 구조

### AiCallHistory (`ai_call_history` collection)

```
{
  id, useCase, model, success, failureType,
  tokensUsed, durationMs, calledAt

  index: {useCase: 1, success: 1}   ← getAiCallHistory 필터
  index: {calledAt}                  ← @Indexed
}
```

### ActivityLog (`activity_logs` collection)

```
{
  id, userId, action, resourceType, resourceId, createdAt

  index: {userId}   ← @Indexed
}
```

---

## 핵심 플로우

### AI 호출 기록

```
AiStructuredExtractorImpl (AI 호출 성공/실패 후)
  → AuditService.recordAiCall(AiCallHistory)
    → aiCallHistoryRepository.save()
    → on Exception: log.error + swallow (핵심 서비스에 예외 전파 없음)
```

### 활동 기록

```
AuditEventListener (@Async "eventExecutor")
  → onResumeUploaded  (AFTER_COMMIT): recordActivity(userId, "RESUME_UPLOADED", ...)
  → onResumeAnalyzed  (AFTER_COMMIT): recordActivity(userId, "RESUME_ANALYZED", ...)
  → onResumeAnalysisFailed: recordActivity(userId, "RESUME_ANALYSIS_FAILED", ...)
```

이벤트: 현재 resume 도메인 이벤트만 수신. GitHub/Job/Match 이벤트는 미수신.

### AI 호출 통계 (getStats)

```
GET /api/v1/admin/ai-calls/stats
  → MongoAiCallHistoryRepository.getStats()
    → @Cacheable("aiCallStats")  ← 캐시 히트 시 집계 쿼리 생략
    → MongoDB Aggregation: $group → totalCalls, successfulCalls, failedCalls, totalTokensUsed, avgDurationMs
```

---

## 운영 주의사항

### A. 동시성 / 분산 환경

- **병렬 AI 호출 → 병렬 save()**: 여러 AI 호출이 동시에 `recordAiCall` 호출 가능. MongoDB 단일 문서 삽입은 원자적 — 동시성 문제 없음 ✅
- **ActivityLog 순서 보장 없음**: `@Async` → 이벤트 순서 비결정적. 감사 용도이므로 수용 가능.

### B. DB / 쿼리 성능

| 쿼리 | 인덱스 | 비고 |
|------|--------|------|
| `findWithFilters(useCase, success, lastId)` | `{useCase, success}` compound ✅ | 커서 기반 (lastId → `_id < lastId`) |
| `getStats()` | 전체 컬렉션 집계 ⚠️ | `@Cacheable("aiCallStats")` — TTL/evict 미설정 시 stale 위험 |
| `findByUserId` (ActivityLog) | `userId @Indexed` ✅ | 현재 쿼리 미존재; 향후 사용자별 조회 시 사용 |

**고볼륨 쓰기**: AI 호출마다 + 사용자 활동마다 MongoDB 개별 삽입 → 트래픽 증가 시 쓰기 병목.
- 대응: 배치 삽입 or 비동기 큐 → 주기적 bulk insert

### C. AI 호출 통계 캐시 (`@Cacheable("aiCallStats")`)

```
캐시 키:   aiCallStats (파라미터 없음 → 단일 엔트리)
TTL:       설정 없음 ⚠️ — 기본 Spring Cache = TTL 미설정 (Caffeine 등 설정에 따라 다름)
무효화:    없음 ⚠️ — AI 호출 증가해도 캐시 갱신 안 됨
```

- Redis / Caffeine 설정이 없으면 애플리케이션 재시작 전까지 stale 통계 반환 가능
- 대응: TTL 설정 (e.g., 5분) 또는 recordAiCall 후 `@CacheEvict("aiCallStats")`

### D. 외부 의존성 장애 격리

| 의존성 | 장애 시 동작 | 격리 |
|--------|------------|------|
| MongoDB (recordAiCall) | Exception → log.error + 반환 | ✅ try-catch 삼킴 |
| MongoDB (recordActivity) | Exception → log.error + 반환 | ✅ try-catch 삼킴 |

감사 기록 실패가 핵심 서비스(AI 추출, 이력서 분석 등)를 중단시키지 않음. 이는 의도된 설계.

### E. 메모리 / 스레드

- `getStats()` 집계 쿼리: 전체 `ai_call_history` 컬렉션 집계 → 레코드 수 증가 시 느려짐. `@Cacheable` 필수.
- `ActivityLog` 보존 정책 없음 — 로그 누적 시 컬렉션 무한 증가. TTL index 고려.

### F. 보안 / 데이터 무결성

| 항목 | 상태 |
|------|------|
| Admin only | `@PreAuthorize("hasRole('ADMIN')")` 클래스 레벨 ✅ |
| 사용자 활동 로그 — userId 기반 | `recordActivity(userId, ...)` — 호출처에서 userId 주입 ✅ |
| AiCallHistory — 민감 데이터 없음 | 프롬프트/응답 본문 저장 없음 ✅ (useCase, model, 토큰 수만 기록) |
| ActivityLog 미노출 | API 없음 — DB 직접 조회만 가능 ✅ |

---

## 테스트 커버리지 매트릭스

| 테스트 클래스 | 유형 | 커버 시나리오 |
|--------------|------|--------------|
| `AuditControllerTest` | WebMvcTest | getAiCallHistory admin 200, non-admin 403, getAiCallStats admin 200, non-admin 403 |
| `AuditServiceTest` | Unit | recordAiCall save, recordAiCall 예외 삼킴, recordActivity save, recordActivity 예외 삼킴 |

### 커버리지 갭

| 누락 시나리오 | 우선순위 |
|--------------|---------|
| AuditEventListener (이벤트 수신 → recordActivity 호출 검증) | 중 |
| getAiCallHistory 커서 페이지네이션 (cursor decode, hasNext) | 중 |
| getStats 캐시 스탈 (TTL 미설정 시) | 중 |
| ActivityLog 미조회 API (향후 조회 기능 추가 시) | 낮음 |

---

## 알려진 제약 및 TODO

| # | 제약 | 영향 | 권장 조치 |
|---|------|------|-----------|
| 1 | `aiCallStats` 캐시 TTL/evict 없음 | 통계 stale | `CacheConfig`에 TTL 5분 설정 또는 `@CacheEvict` on recordAiCall |
| 2 | 고볼륨 AI 호출 시 MongoDB 개별 삽입 | 쓰기 병목 | 배치 삽입 또는 비동기 버퍼링 |
| 3 | ActivityLog TTL 정책 없음 | 로그 무한 누적 | MongoDB TTL index (`createdAt`, expireAfterSeconds) |
| 4 | AuditEventListener resume 도메인만 수신 | GitHub/Job 이벤트 감사 누락 | 감사 대상 도메인 확장 (GithubSyncedEvent 등) |

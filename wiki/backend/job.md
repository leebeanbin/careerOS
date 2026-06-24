# Job Domain

## 도메인 책임

수집(Raw) → 정규화(Normalized) → 검색/매칭 지원.  
수집 소스: Greenhouse, Lever, Ashby, Saramin. 정규화: AI 구조화 추출 + 임베딩 생성.

---

## API 표면

### User API

| Method | Endpoint | 응답코드 | 설명 |
|--------|----------|---------|------|
| GET | `/api/v1/jobs` | 200 | 공고 검색. Query: `keyword, country, roleCategory, employmentType, remoteType, experienceLevel, source, skill, size, cursor, semantic(bool)` |
| GET | `/api/v1/jobs/{jobId}` | 200 | 공고 상세 |
| POST | `/api/v1/jobs/{jobId}/apply-click` | 200 | 지원 링크 클릭 기록 + applyUrl 반환 |
| POST | `/api/v1/jobs/{jobId}/save` | **201** | 공고 북마크 저장 (중복 시 no-op) |
| DELETE | `/api/v1/jobs/{jobId}/save` | **204** | 공고 북마크 삭제 |
| GET | `/api/v1/jobs/saved` | 200 | 저장 공고 목록 |
| GET | `/api/v1/jobs/{jobId}/similar` | 200 | 유사 공고 목록 (벡터 검색, default 10개) |

### Admin API

| Method | Endpoint | 응답코드 | 권한 | 설명 |
|--------|----------|---------|------|------|
| POST | `/api/v1/jobs` | **201** | ADMIN | 공고 수동 등록 |
| GET | `/api/v1/jobs/admin` | 200 | ADMIN | 공고 목록 (status/source 필터) |
| PATCH | `/api/v1/jobs/{jobId}/status` | 200 | ADMIN | 공고 상태 변경 |

---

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

---

## 운영 주의사항

### A. 동시성 / 분산 환경

| 시나리오 | 위험도 | 현황 | 대응 |
|----------|--------|------|------|
| 동일 소스 동시 수집 | 낮음 | `@DistributedLock(key='lock:collector:{source}')` ✅ | |
| 동시 정규화 (동일 rawJobId) | 낮음 | IN_PROGRESS 상태 먼저 저장 후 처리 ✅ | |
| saveJob 동시 요청 | 낮음 | `{userId, jobId}` unique compound index → 중복 방지 ✅ | |

### B. DB / 쿼리 성능

| 쿼리 | 인덱스 | 비고 |
|------|--------|------|
| 키워드 검색 | MongoDB Atlas Search | FTS — 정의: `docs/specs/11_Database_Index_And_Migration_Spec.md` |
| 시맨틱 검색 | Atlas Vector Search (임베딩 코사인 유사도) | `semantic=true` 파라미터 |
| `findByStatus(EXPIRED)` | `{status}` 인덱스 ⚠️ | MatchCleanupScheduler 사용 |
| `findByIds(jobIds)` | `_id` list IN ✅ | 매칭 목록 bulk 조회 |
| `findAllByUserId` (SavedJob) | `{userId}` 인덱스 필요 ⚠️ | 저장 공고 목록 |

### C. 외부 의존성 장애 격리

| 의존성 | 장애 시 동작 | 격리 |
|--------|------------|------|
| AI 정규화 실패 | `normalizationStatus=FAILED` → nack 재시도 | ✅ |
| EmbeddingClient 실패 | 임베딩 없이 저장 (NEEDS_REVIEW 상태) | ✅ |
| Greenhouse/Lever API | 수집 실패 → log.error + 이벤트 발행 | ✅ |

### D. 큐 / 비동기 처리

- **JobNormalizationWorker**: `fixedDelay` 기반 소비. 수집량 급증 시 큐 누적 주의.
- **DLQ 없음**: 정규화 실패 시 nack 무한 재시도 가능 → FAILED 상태로 마킹 후 ack 처리 권장.
- **JobExpiryScheduler**: 만료 공고 정기 정리 → 처리 건수 많으면 실행 시간 초과 위험.

### E. 메모리 / 스레드

- `consecutiveMissingRuns` 추적: 수집 run마다 전체 활성 Job 순회 → 공고 수 증가 시 부하.
- `getSavedJobs`: 페이지네이션 없이 전체 저장 공고 반환 ⚠️ — 사용자 수 많은 공고 저장 시 OOM.

### F. 보안 / 데이터 무결성

| 항목 | 상태 |
|------|------|
| 공고 수동 등록 Admin only | `@PreAuthorize("hasRole('ADMIN')")` ✅ |
| applyClick 중복 기록 | ApplyClick 이벤트 중복 발행 가능 — 분석용이므로 허용 ✅ |
| 정규화 스키마 검증 | `JobNormalizationValidator` — 신뢰도 임계치 미달 시 NEEDS_REVIEW ✅ |

---

## 테스트 커버리지 매트릭스

| 테스트 클래스 | 유형 | 커버 시나리오 |
|--------------|------|--------------|
| `JobControllerTest` | WebMvcTest | searchJobs 200, getJob 200, applyClick 200, saveJob 201, unsaveJob 204, getSavedJobs 200, createJob[ADMIN] 201, updateJobStatus[ADMIN] 200 |
| `JobTest` | Unit | Job entity 상태 전이, isActive, expire |
| `MongoJobRepositoryTest` | Integration (Testcontainers) | 쿼리 DSL 필터, 커서 페이지네이션 |
| `JobNormalizationServiceTest` | Unit | AI 성공, 신뢰도 미달→NEEDS_REVIEW, 실패→FAILED |
| `JobEmbeddingServiceTest` | Unit | 임베딩 생성, 실패 폴백 |
| `JobServiceTest` | Unit | searchJobs, getJob, saveJob/unsaveJob 중복 |
| `JobServiceSemanticSearchTest` | Unit | semantic=true 벡터 검색 분기 |
| `JobExpirySchedulerTest` | Unit | consecutiveMissingRuns 임계치, EXPIRED 상태 전이 |

### 커버리지 갭

| 누락 시나리오 | 우선순위 |
|--------------|---------|
| findSimilarJobs 엔드포인트 컨트롤러 테스트 | 낮음 |
| getSavedJobs 페이지네이션 없음 (OOM 위험) | 중 |
| JobNormalizationWorker (nack, NEEDS_REVIEW 처리) | 중 |

---

## 알려진 제약 및 TODO

| # | 제약 | 영향 | 권장 조치 |
|---|------|------|-----------|
| 1 | `getSavedJobs` 페이지네이션 없음 | 다수 저장 시 OOM | 커서 페이지네이션 도입 |
| 2 | DLQ 없음 (JobNormalizationWorker) | 영구 실패 메시지 큐 누적 | 재시도 카운터 + DLQ |
| 3 | consecutiveMissingRuns 전체 활성 Job 순회 | 공고 수 증가 시 부하 | 인덱스 최적화 + 배치 청크 처리 |
| 4 | `{userId}` SavedJob 인덱스 없음 | getSavedJobs 컬렉션 스캔 | `{userId:1, savedAt:-1}` index |

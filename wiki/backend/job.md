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

## 수집 → 정규화 파이프라인

```
JobCollectionScheduler → JobCollectionService.run(source)
  @DistributedLock(key='lock:collector:{source}')
  → collector.collect() → RawJobPayload[]
  → rawJobRepository.upsert() (source + sourceJobId dedup)
  → RawJobCollectedEvent

RawJobCollectedEvent
  → JobEventListener → Redis queue:job-normalization 큐잉

JobNormalizationWorker
  → RawJob.normalizationStatus = IN_PROGRESS
  → JobNormalizer.normalize(rawJob)
     → AI 추출 → JobNormalizationValidator 스키마 검증
     → 신뢰도 통과: Job(status=ACTIVE)
     → 신뢰도 미달: Job(status=NEEDS_REVIEW)
     → Job 저장 → 임베딩 생성 → JobNormalizedEvent

JobNormalizedEvent
  → MatchEventListener: 관련 후보자 재계산 큐잉
```

## JobNormalizationStatus

```
PENDING       — 수집됨, 정규화 대기
IN_PROGRESS   — 정규화 작업 중
NORMALIZED    — 정규화 완료, Job 문서 존재
FAILED        — 최대 재시도 후 실패
NEEDS_REVIEW  — AI 완료했으나 신뢰도 낮은 필드 감지
```

## JobNormalizationValidator

AI 출력 검증:
- 필수 필드(normalizedTitle, roleCategory, employmentType, remoteType) 존재 + UNKNOWN 미허용.
- 필수 스킬마다 evidenceText 존재.
- `roleConfidence >= 0.7` 확인.

검증 실패 시 `NEEDS_REVIEW` 마킹 — 저장 및 검색은 가능하나 사람 검토 필요 플래그. 임베딩 생성은 `NORMALIZED` 전환 전 생략.

## 중복 제거

1. **소스 레벨**: `source + sourceJobId` → upsert (contentHash 변경 시 업데이트)
2. **콘텐츠 레벨**: 동일 contentHash → 정규화 생략
3. **크로스 소스** (향후): 동일 회사 + 직책 + 위치 + 유사 설명

## 만료 규칙

| 조건 | 동작 |
|------|------|
| 소스에 종료일 포함 | 종료일 이후 EXPIRED |
| 3회 연속 수집에서 미출현 (Greenhouse/Lever/Ashby) | EXPIRED |
| 소스 URL 404 반환 | EXPIRED |
| 신선도 신호 없음 (미지 소스) | 45일 후 EXPIRED |
| Saramin | 종료일 있으면 사용, 없으면 45일 규칙 |

`Job` 문서에 `lastSeenRunId`, `consecutiveMissingRuns` 저장.  
수집 run 후 미출현 Job의 `consecutiveMissingRuns` 증가 → 임계치 도달 시 EXPIRED + `JobExpiredEvent`.

```
JobExpiredEvent
  → Atlas Search 인덱스 항목 제거 (키워드 검색 제외)
  → Vector 인덱스 항목 제거 (시맨틱 검색 제외)
  → MatchEventListener: 해당 job의 Match 문서 STALE 마킹
```

## 정규화 필드

Title / Company / Source / Source URL / Apply URL / Role category / Country / Remote type / Employment type / Experience level / Required skills / Preferred skills / Embedding

## SavedJob

후보자가 활성 공고 북마크. 멱등 설계 — 이미 저장된 공고 재저장은 no-op, 저장 안 된 공고 삭제도 no-op.

- `saved_jobs` 컬렉션 (`{userId, jobId}` unique compound index).
- 저장/삭제는 별도 명시 엔드포인트 — toggle 없음.
- 커서 페이지네이션, `savedAt DESC` 정렬.
- 공고 만료 시 saved 레코드 유지 — 목록에서 expired 표시.

## 검색: Atlas Search vs Vector Search

| 모드 | 기술 | 사용 조건 |
|------|------|---------|
| 키워드 검색 | MongoDB Atlas Search | 검색어 입력 — 제목/설명/회사/스킬 텍스트 관련도 |
| 시맨틱 검색 | Atlas Vector Search (임베딩 코사인 유사도) | 후보자-공고 매칭, 유사 공고, 애매한 의도 |
| 필터 전용 | MongoDB 표준 쿼리 | 국가/리모트/경력 구조 필터 (텍스트/임베딩 없음) |

두 인덱스 정의: `docs/specs/11_Database_Index_And_Migration_Spec.md` 섹션 2.

## Job 규칙

- Raw payload 항상 보존.
- Source URL 필수. Apply URL 선택.
- Apply URL 없는 공고는 검색 가능하나 Apply CTA 미표시.
- 정규화는 contentHash 기준 멱등.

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
| `findByUserIdWithCursor` (SavedJob) | `{userId, savedAt: -1}` CompoundIndex ✅ | 커서 페이지네이션 |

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
- `getSavedJobs`: `cursor` + `size` 기반 커서 페이지네이션 ✅ — OOM 위험 제거 완료.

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
| JobNormalizationWorker (nack, NEEDS_REVIEW 처리) | 중 |

---

## 알려진 제약 및 TODO

| # | 제약 | 영향 | 권장 조치 |
|---|------|------|-----------|
| 1 | DLQ 없음 (JobNormalizationWorker) | 영구 실패 메시지 큐 누적 | 재시도 카운터 + DLQ |
| 2 | consecutiveMissingRuns 전체 활성 Job 순회 | 공고 수 증가 시 부하 | 인덱스 최적화 + 배치 청크 처리 |

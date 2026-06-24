# Collector Domain

## 도메인 책임

외부 채용 소스(Greenhouse, Lever, Ashby, Saramin, Wanted, RemoteOk)에서 공고를 수집하고  
`RawJob`으로 저장 + `RawJobCollectedEvent` 발행 → 정규화 파이프라인 진입.

---

## API 표면

HTTP 엔드포인트 없음. `JobCollectionScheduler`가 소스별 cron으로 트리거.

---

## 수집 파이프라인

```
JobCollectionScheduler.collect{Source}()  [cron per source]
  └── JobCollectionServiceImpl.runCollection(List.of(source), false)
        └── for each JobSourceConfig:
              runForConfig(config, force)
                → CollectionRun.start(source)  → save
                → publishEvent(JobCollectionStartedEvent)
                → collector = collectors.stream().filter(c -> c.supports(config)).findFirst()
                → collectWithRetry(collector, config)
                    → exponential backoff (ResourceAccessException | HttpServerErrorException)
                    → max-retries: app.collector.max-retries (default 3)
                → for each RawJobPayload:
                    → upsertRawJob(payload, runId)
                        → findBySourceAndSourceJobId → if exists + contentHash changed → updateContent
                        → else → RawJob.create()
                    → publishEvent(RawJobCollectedEvent)   → JobNormalizationWorker 큐 진입
                → run.complete() / run.fail()
                → recordRunMetrics
```

`RawJobCollectedEvent` → `JobEventListener` → `queue:job-normalization` 큐잉 → 정규화

---

## JobCollector 인터페이스

```java
public interface JobCollector {
    JobSource source();
    boolean supports(JobSourceConfig config);
    CollectionResult collect(JobSourceConfig config, JobCollectionRequest request);
}
```

`supports(JobSourceConfig)` — 해당 config의 source가 이 collector가 담당하는 소스인지 확인.

---

## 수집 소스

| Collector | Auth | Rate Limit | Cron 기본값 |
|-----------|------|-----------|------------|
| GreenhouseCollector | 없음 (public board API) | 낮음 | `0 */30 * * * *` |
| LeverCollector | Basic Auth (API key) | 낮음 | `0 */30 * * * *` |
| AshbyCollector | Basic Auth (`jobsRead` scope) | 중간 | `0 */30 * * * *` |
| SaraminCollector | `access-key` 헤더 | 일별 쿼터 제한 | `0 */60 * * * *` |
| WantedCollector | API key | 중간 | `0 */60 * * * *` |
| RemoteOkCollector | 없음 (RSS/public API) | 낮음 | `0 0 */6 * * *` |

### Greenhouse
- Board token per company → `JobSourceConfig.token`
- `GET /v1/boards/{token}/jobs` → `jobs[]` 파싱
- contentHash: SHA-256(title + description)

### Lever
- `GET https://api.lever.co/v0/postings/{companyId}` — Basic Auth
- `commitment` → `EmploymentType` 변환

### Ashby
- `listedOnly=true` 필수 (내부 미공개 포지션 제외)
- 404 응답 → 해당 config 건너뜀

### Saramin
- `access-key` 헤더 + 일별 쿼터 → 쿼터 초과 시 경고 로그 + run 종료
- error code 1-4 → INVALID_REQUEST (재시도 없음)
- error code 99 → EXTERNAL_API_FAILED (재시도 1회)

### RemoteOk
- 공개 JSON API — 인증 불필요. 6시간마다 수집.

---

## CollectionRun 엔티티

```
collection_runs collection
  compound index: {source: 1, startedAt: -1}

status 전이:
  RUNNING → COMPLETED          (모두 성공)
  RUNNING → PARTIAL_SUCCESS    (일부 upsert 실패)
  RUNNING → FAILED             (전체 실패 or 컬렉터 없음)
```

---

## 중복 제거

1. `source + sourceJobId` — `rawJobRepository.findBySourceAndSourceJobId()` 기반 upsert
2. `contentHash` 동일 → title/description 업데이트 없이 save만 (RawJobCollectedEvent는 발행함)
3. contentHash 변경 → `updateContent()` → RawJobCollectedEvent → 재정규화

---

## 운영 주의사항

### A. 동시성 / 분산 환경

| 시나리오 | 위험도 | 현황 | 대응 |
|----------|--------|------|------|
| 같은 소스 동시 수집 (다중 Pod) | 중간 | `@DistributedLock` 코드에 없음 ⚠️ | `JobCollectionServiceImpl.runForConfig`에 `@DistributedLock(key='lock:collector:{source}')` 추가 필요 |
| 스케줄러 단일 스레드 블로킹 | 중간 | Spring 기본 스케줄러 풀 = 1 스레드. `collectGreenhouse` 30분 초과 시 `collectLever` 등 지연 | `TaskScheduler` 스레드 풀 증가 또는 `@Async` 병렬 분리 |
| 수집 중복 실행 (cron 겹침 없음) | 낮음 | cron은 동일 시각 중복 없음 ✅ | |

### B. DB / 쿼리 성능

| 쿼리 | 인덱스 | 비고 |
|------|--------|------|
| `findBySourceAndSourceJobId` | `{source, sourceJobId}` unique index 필요 ⚠️ | 매 payload 중복 체크 — 인덱스 없으면 컬렉션 스캔 |
| `findAllEnabled` (JobSourceConfig) | `{enabled: 1}` index 필요 ⚠️ | runCollection null source 시 사용 |
| `findBySourceAndEnabled` | `{source, enabled}` 복합 index 필요 ⚠️ | 특정 source 수집 시 |
| `save(CollectionRun)` | `{source, startedAt}` compound index ✅ | 이력 조회용 |

### C. 외부 의존성 장애 격리

| 의존성 | 장애 시 동작 | 격리 |
|--------|------------|------|
| Greenhouse/Lever API 503 | exponential backoff 재시도 (최대 maxRetries) | ✅ `collectWithRetry` |
| Saramin API 쿼터 초과 | warning 로그 + run 부분 완료 | ✅ |
| 단일 payload upsert 실패 | failedCount++ + warning 추가, 다음 payload 계속 | ✅ |
| 컬렉터 없는 소스 | run.fail("No collector...") + 다음 config 계속 | ✅ |

**Retry Storm 위험**: `Thread.sleep(delay)` 블로킹 재시도. 지연이 `retryDelayMs × 2^attempt` → 3회 실패 시 최대 `0 + 2000 + 4000 = 6000ms` 블로킹. 스레드 풀 1개 환경에서 다른 소스 수집 지연.

### D. 큐 / 비동기 처리

- **RawJobCollectedEvent → JobNormalizationWorker**: DLQ 없음 — wiki/backend/job.md 참조
- **JobCollectionScheduler**: 소스마다 별도 cron 메서드 → 단일 스레드 풀에서 순차 실행
- 수집량 급증 (Greenhouse에서 10,000개 신규 공고) → `RawJobCollectedEvent` 10,000개 큐잉 → 정규화 큐 폭증

### E. 메모리 / 스레드

- `result.payloads()`: 소스 한 번 수집에 전체 payload 리스트 메모리 로드 → 대규모 소스(10,000+)는 스트리밍 고려
- `collectWithRetry` Thread.sleep 블로킹: 비동기 스케줄러 분리 전까지 스레드 점유

### F. 보안 / 데이터 무결성

| 항목 | 상태 |
|------|------|
| API key 로그 노출 | JobSourceConfig.token 필드 로그에 포함 주의 — LoggingAspect PII 필터 적용 여부 확인 필요 |
| raw payload 보존 | `RawJob.rawPayload` (원문 JSON) 항상 저장 ✅ |
| contentHash 기반 변경 감지 | SHA-256 hash → 변경 여부 정확 판단 ✅ |
| 소스별 분리 수집 | 소스 간 데이터 혼입 없음 (source+sourceJobId unique) ✅ |

---

## 테스트 커버리지 매트릭스

| 테스트 클래스 | 유형 | 커버 시나리오 |
|--------------|------|--------------|
| `JobCollectionServiceTest` | Unit | 신규 upsert+이벤트, 중복 무변경 스킵, 중복 변경 업데이트, 부분 실패, 컬렉터 없음, 재시도 성공, 재시도 전부 실패 |
| `GreenhouseCollectorTest` | WireMock | 정상 수집, 빈 목록, 503 응답, 필드 누락 |
| `LeverCollectorTest` | WireMock | 정상 수집, 빈 응답 |
| `AshbyCollectorTest` | WireMock | 정상 수집, 404 graceful |
| `SaraminCollectorTest` | WireMock | 정상 수집, 에러코드 처리 |
| `WantedCollectorTest` | WireMock | 정상 수집 |
| `RemoteOkCollectorTest` | WireMock | 정상 수집 |

### 커버리지 갭

| 누락 시나리오 | 우선순위 |
|--------------|---------|
| `JobCollectionSchedulerTest` (스케줄러 → service 호출 검증) | 낮음 |
| 동시 수집 분산 락 부재 (다중 Pod 중복 수집) | 중 |
| 대량 payload 메모리 압박 | 낮음 |

---

## 알려진 제약 및 TODO

| # | 제약 | 영향 | 권장 조치 |
|---|------|------|-----------|
| 1 | `@DistributedLock` 없음 | 다중 Pod 동일 소스 중복 수집 | `runForConfig`에 `@DistributedLock(key="lock:collector:{source}")` 추가 |
| 2 | 스케줄러 단일 스레드 풀 | 한 소스 수집 지연 시 전체 수집 지연 | `@Async` 병렬 분리 또는 TaskScheduler 풀 확장 |
| 3 | `Thread.sleep` 블로킹 재시도 | 스레드 점유 중 다른 수집 차단 | 비동기 재시도 or retry-backoff 큐 |
| 4 | `findBySourceAndSourceJobId` 인덱스 없음 | payload 수 × 컬렉션 스캔 | `{source:1, sourceJobId:1}` unique index |
| 5 | DLQ 없음 (정규화 큐) | 정규화 실패 메시지 누적 | wiki/backend/job.md 참조 |

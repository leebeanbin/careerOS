# Matching Domain

## 도메인 책임

후보자(CandidateGraph)와 채용 공고(Job) 간 적합도 점수 계산, 설명 생성, 강력 매칭 이벤트 발행.

---

## API 표면

| Method | Endpoint | 응답코드 | 설명 |
|--------|----------|---------|------|
| GET | `/api/v1/matches` | 200 | 내 매칭 목록 (Redis 캐시 우선, 최고점 순) |
| GET | `/api/v1/matches/{matchId}` | 200 | 매칭 상세 (점수 분해 + 설명) |
| PATCH | `/api/v1/matches/{matchId}/hide` | **204** | 매칭 숨기기 (캐시 무효화 포함) |

---

## 점수 공식 v1

| 항목 | 비중 |
|------|------|
| 스킬 매칭 (Skill Match) | 45% |
| 근거 매칭 (Evidence Match) | 25% |
| 역할 적합 (Role Fit) | 15% |
| 선호도 적합 (Preference Fit) | 10% |
| 신선도 (Freshness) | 5% |

- `StrongMatch` 임계값: **score > 70**
- 점수는 결정론적(Deterministic) — AI는 설명만, 점수 계산에 관여 없음

![Match Score Breakdown](../../docs/backend/architecture/match-score-breakdown.png)

---

## 핵심 플로우

### 재계산 트리거

```
CandidateGraphUpdatedEvent (이력서/GitHub 변경)
  → MatchEventListener
    → 해당 userId의 모든 Match → stale=true 마킹
    → userId별 활성 jobId마다 queue:match-recalculation 큐잉

JobNormalizedEvent (공고 내용 변경)
  → MatchEventListener
    → 해당 jobId의 모든 Match → stale=true 마킹
    → 해당 jobId의 모든 userId마다 큐잉
```

### 계산 파이프라인

```
MatchRecalculationWorker (@Scheduled fixedDelay=2000ms)
  → Redis RPOP queue:match-recalculation {userId, jobId, reason}
  → MatchService.calculateMatch(userId, jobId)
    → candidateGraphRepository.findByUserId(userId) [없으면 skip]
    → jobRepository.findById(jobId) [없거나 비활성 → skip]
    → CandidatePreference.findByUserId → 없으면 defaultPreference
    → matchRepository.findByUserIdAndJobId → 없으면 Match.pending()
    → MatchCalculator.calculate(graph, job, preference) → ScoreBreakdown
    → MatchExplanationBuilder.build(graph, job, preference, breakdown) → MatchExplanation
    → match.applyScore(breakdown, explanation, graphVersion)
    → matchRepository.save()
    → publishEvent(MatchCalculatedEvent)    → 캐시 무효화
    → score > 70 → publishEvent(StrongMatchFoundEvent)
                    → NotificationService.createNotification(STRONG_MATCH_FOUND)
    meterRegistry.counter("careeros.match.calculation.total", "status", "success/failure")
```

### Staleness 메커니즘

```
match.stale = true 조건:
  - CandidateGraph.version 변경 (이력서 업데이트/GitHub 재동기화)
  - Job.contentHash 변경 (공고 내용 변경)

stale=true인 매칭: 이전 점수 그대로 반환 + {stale: true} 플래그
재계산 완료 후: stale=false, score 갱신
```

### Redis 캐시

```
key:   match:user:{userId}:top
TTL:   30분
값:    List<MatchDto.ListItem> (상위 N개 by score)
무효화: MatchCalculatedEvent (AFTER_COMMIT) 또는 hideMatch()
```

---

## 운영 주의사항

### A. 동시성 / 분산 환경

| 시나리오 | 위험도 | 현황 | 대응 |
|----------|--------|------|------|
| 동일 (userId, jobId) 동시 재계산 | 낮음 | `@DistributedLock(key='lock:match:{userId}:{jobId}', leaseTime=10s)` ✅ 적용 완료 | |
| CandidateGraph 업데이트 → 활성 Job 수십개 동시 큐잉 | 중간 | 대규모 공고 풀이면 큐 폭증 | 배치 단위 큐잉 또는 rate-limited enqueue |
| 캐시 Stampede | 낮음 | 캐시 만료 시 동시 listMatches → DB 중복 조회 | 짧은 TTL + `@DistributedLock` 또는 캐시 warm-up |

### B. DB / 쿼리 성능

| 쿼리 | 인덱스 | 비고 |
|------|--------|------|
| `findVisibleByUserId` | `{userId, status}` index 필요 ⚠️ | HIDDEN 제외 필터 포함 |
| `findByUserIdAndJobId` | `{userId, jobId}` 복합 인덱스 필요 ⚠️ | 재계산 시 매 건 조회 |
| `findByIds(jobIds)` | `_id` list IN 조회 ✅ | 단건 N+1 방지 (bulk load) |
| `deleteByJobId` | `{jobId}` index 필요 ⚠️ | 만료 공고 정리 스케줄러 |
| `findByStatus(EXPIRED)` (JobRepository) | `{status}` index 필요 ⚠️ | MatchCleanupScheduler 사용 |

### C. 외부 의존성 장애 격리

- **MeterRegistry**: 계산 성공/실패 카운터 ✅ — 메트릭 기반 알람 가능
- **Redis 캐시**: 다운 시 listMatches → DB 직접 조회 (자연 폴백) ✅
- **Redis 큐**: enqueue 실패 시 이벤트 리스너에서 log.error, 재계산 유실 ⚠️

### D. 큐 / 비동기 처리

- **fixedDelay=2000ms**: Resume(1000ms)보다 느린 소비. 공고 업데이트 급증 시 큐 누적 주의.
- **jobId=null 메시지**: Worker에서 스킵 처리(log.warn) ✅ — unbounded scan 방지.
- **DLQ 없음**: nack 시 무한 재시도 — 영구 실패 메시지 처리 전략 필요.
- **MatchCleanupScheduler**: `cron 0 30 3 * * *` (매일 03:30) — 만료 공고 match 삭제. EXPIRED Job 전체 로드 → OOM 위험 (Job 수 많을 시).

### E. 메모리 / 스레드

- `listMatches` → `loadJobMap`: match의 jobId 목록 만큼 batch 조회 ✅
- `MatchCleanupScheduler.removeMatchesForExpiredJobs()`: `findByStatus(EXPIRED)` → 전체 로드. Job 수 증가 시 페이지네이션 필요.

### F. 보안 / 데이터 무결성

| 항목 | 상태 |
|------|------|
| 소유권 검증 | `match.assertOwnership(userId)` — getMatch, hideMatch ✅ |
| 점수 무결성 | 결정론적 공식. AI 설명 실패 시 rule-based 폴백 ✅ |
| 캐시 일관성 | 캐시 무효화 hideMatch 즉시 처리 ✅ |
| 스코어 조작 가능성 | 서비스 내부에서만 calculateMatch 호출 ✅ |

---

## 테스트 커버리지 매트릭스

| 테스트 클래스 | 유형 | 커버 시나리오 |
|--------------|------|--------------|
| `MatchControllerTest` | WebMvcTest | listMatches 200, listMatches 빈결과, getMatch 200, getMatch 없음 404, hideMatch 204, hideMatch 타인 403 |
| `MatchCalculatorTest` | Unit | 스킬 매칭 점수, 증거 보너스, 역할 적합, 선호도 미스매치 패널티, 신선도 감소 |
| `MatchServiceTest` | Unit | calculateMatch 그래프 없음 skip, job 없음 skip, job 만료 skip, 성공+이벤트 발행, strongMatch 이벤트, 계산 실패 마킹, listMatches 캐시 히트/미스 |
| `MatchEventListenerTest` | Unit | onCandidateGraphUpdated stale 마킹+캐시 무효화+큐잉, onJobNormalized stale 마킹, onMatchCalculated 캐시 무효화 |
| `MatchCleanupSchedulerTest` | Unit | 만료 공고 match 삭제, 부분 실패 継続, 만료 공고 없음 skip |
| `MatchRecalculationWorkerTest` | Unit | null 메시지 skip, 유효 메시지 계산+ack, jobId=null ack without 계산, 잘못된 JSON nack, 서비스 예외 nack |

### 커버리지 갭

| 누락 시나리오 | 우선순위 |
|--------------|---------|
| Redis 캐시 히트/미스 통합 테스트 (Testcontainers) | 중 |

---

## 알려진 제약 및 TODO

| # | 제약 | 영향 | 권장 조치 |
|---|------|------|-----------|
| 1 | `{userId, jobId}` 복합 인덱스 없음 | 재계산마다 전체 스캔 | MongoDB index: `{userId:1, jobId:1}` unique |
| 2 | MatchCleanupScheduler EXPIRED Job 전체 로드 | Job 수 증가 시 OOM | 커서 기반 배치 처리 |
| 3 | DLQ 없음 | 영구 실패 재계산 메시지 큐 누적 | 재시도 카운터 + DLQ |
| 4 | 캐시 Stampede 방어 없음 | TTL 만료 동시 요청 → DB 과부하 | 분산 락 또는 SWR(Stale-While-Revalidate) 패턴 |

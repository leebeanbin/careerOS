# Runbook: Match Recalculation Queue Backlog

🌐 [English](./match-recalculation-backlog.md) | **한국어**

**증상:** 매칭 점수가 수분~수십분째 갱신되지 않음. `careeros_queue_depth{queue="match-recalculation"}` 가 지속 상승.

> [!WARNING]
> **매칭 점수 재계산 지연 상황 (Match Score Recalculation Delay)**: 사용자 이력서 수정이나 대형 채용공고 동기화가 급증하면 Redis 큐 깊이가 올라갈 수 있습니다. 큐가 막히면 점수 매칭 알림이 작동하지 않으므로, Worker가 정상적으로 메인 스레드나 Redis에 붙어 작동 중인지 ECS와 Redis 상태를 먼저 빠르게 점검해야 합니다.

---

## 1. 상황 파악

```bash
# Redis 큐 길이 확인
redis-cli LLEN careeros:queue:match-recalculation

# Worker 로그 확인 (최근 10분)
aws logs tail /ecs/careeros-app --filter-pattern "MatchRecalculationWorker" --since 10m

# Worker 태스크 헬스 확인
aws ecs describe-tasks --cluster careeros --tasks $(aws ecs list-tasks --cluster careeros --family match-recalculation-worker --query 'taskArns[0]' --output text)
```

---

## 2. 원인 분류

| 증상 | 원인 |
|------|------|
| 큐 증가 + Worker 로그 정상 | Worker가 1건/2s 처리 → 대규모 그래프 업데이트 burst. 일시적 |
| Worker ERROR 반복 | AI API 타임아웃 또는 레이턴시 증가 → [3a] |
| Worker 로그 없음 | Worker 태스크 다운 → [3b] |
| 큐에 null jobId 메시지 | 코드 버그 → [3c] |

---

## 3. 조치

### 3a. AI API 문제 시

```bash
# AI 호출 실패율 확인
# Grafana: careeros_ai_call_total{status="failure"} rate

# 임시: Worker 중단으로 큐 보존
aws ecs update-service --cluster careeros --service match-recalculation-worker --desired-count 0

# AI 복구 확인 후 재기동
aws ecs update-service --cluster careeros --service match-recalculation-worker --desired-count 1
```

### 3b. Worker 태스크 다운 시

```bash
aws ecs update-service --cluster careeros --service match-recalculation-worker --force-new-deployment
```

### 3c. null jobId 메시지 (버그)

DLQ로 이동된 메시지 확인 후 purge:

```bash
redis-cli LRANGE careeros:queue:match-recalculation:dlq 0 -1
redis-cli DEL careeros:queue:match-recalculation:dlq
```

---

## 4. 큐 긴급 소거 (주의)

> [!CAUTION]
> **파급 범위**: 큐에 있는 모든 미처리 매칭 계산이 누락됩니다.  
> 사용자 매칭 점수가 stale로 유지됩니다. 시니어 승인 후 실행.

```bash
redis-cli DEL careeros:queue:match-recalculation
# 이후 강제 재계산 트리거 필요
```

---

## 5. 사후 처리

1. 알람 조건 및 임계값 검토
2. Worker의 단건-per-tick 구조 개선 검토 (P3 TODO 참고)
3. 영향받은 사용자 수 집계 후 팀 공유

---

[◀ 이전](high-error-rate.ko.md) | [메인 인덱스](../../README.ko.md) | [다음 ▶](github-sync-stuck.ko.md)

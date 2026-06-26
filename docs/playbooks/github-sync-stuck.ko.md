# Runbook: GitHub Sync Stuck / Not Completing

🌐 [English](./github-sync-stuck.md) | **한국어**

**증상:** `syncStatus = RUNNING` 상태가 수분 이상 지속. 사용자가 동기화가 안 된다고 신고.

---

## 1. 상황 파악

```bash
# 특정 사용자의 동기화 상태 확인 (DB 직접 조회)
# MongoDB: db.github_sync_status.find({ userId: <userId>, status: "RUNNING" })

# Worker 로그 확인 (최근 15분)
aws logs tail /ecs/careeros-app --filter-pattern "GithubSyncWorker" --since 15m

# Redis 큐 확인
redis-cli LLEN careeros:queue:github-sync
redis-cli LRANGE careeros:queue:github-sync:inflight 0 -1
```

---

## 2. 원인 분류

| 증상 | 원인 |
|------|------|
| inflight 큐에 메시지 고착 | Worker가 처리 중 크래시 → [3a] |
| GitHub API 503/rate-limit 로그 | GitHub API 장애 → [3b] |
| 분산락 미해제 (`lock:github-sync:*`) | Worker 비정상 종료로 락 잔류 → [3c] |

---

## 3. 조치

### 3a. inflight 고착 메시지 재큐

```bash
# inflight → main queue로 이동 (RPOPLPUSH 역방향)
MSG=$(redis-cli RPOPLPUSH careeros:queue:github-sync:inflight careeros:queue:github-sync)
echo "Requeued: $MSG"
```

### 3b. GitHub API 장애

GitHub Status (https://www.githubstatus.com) 확인.  
복구될 때까지 `RUNNING` 상태 유지. 자동 재시도 로직 확인.

### 3c. 분산락 강제 해제

```bash
# 해당 사용자의 락 키 확인 및 삭제
redis-cli KEYS "lock:github-sync:*"
redis-cli DEL "lock:github-sync:<userId>"
```

락 해제 후 사용자가 다시 동기화를 요청하도록 안내.

---

## 4. syncStatus RUNNING 강제 실패 처리

> 사용자가 재시도할 수 있도록 상태를 FAILED로 업데이트합니다.

```js
// MongoDB
db.github_sync_status.updateOne(
  { syncId: "<syncId>" },
  { $set: { status: "FAILED", completedAt: new Date() } }
)
```

---

## 5. 사후 처리

1. 분산락 leaseTime(30s)이 실제 소요 시간 대비 적절한지 검토
2. Worker 비정상 종료 시 inflight 자동 복구 메커니즘 도입 검토
3. GitHub API 레이트리밋 모니터링 추가

---

[◀ 이전](match-recalculation-backlog.ko.md) | [메인 인덱스](../../README.ko.md) | [다음 ▶](../backend/security/security-config.ko.md)

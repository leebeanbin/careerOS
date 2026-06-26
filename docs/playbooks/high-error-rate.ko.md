# Runbook: High 5xx Error Rate

🌐 [English](./high-error-rate.md) | **한국어**

**증상:** Grafana 알람 — `HighErrorRate` 발화. 5xx 비율 > 5% (5분 기준).

---

## 1. 상황 파악

```bash
# 최근 에러 로그
aws logs filter-log-events \
  --log-group-name /ecs/careeros-app \
  --filter-pattern "ERROR" \
  --start-time $(($(date +%s) - 300))000 \
  --query 'events[*].message' --output text | head -50

# 에러 경로 집계 (CloudWatch Insights)
# fields @timestamp, logger, message
# | filter level = "ERROR"
# | stats count() by logger
# | sort count desc
```

---

## 2. 원인 분류

| 에러 패턴 | 원인 | 조치 |
|-----------|------|------|
| `HikariPool connection timeout` | DB 연결 고갈 | [3a] |
| `MongoTimeoutException` | MongoDB 접속 불가 | [3b] |
| `RedisConnectionException` | Redis 접속 불가 | [3c] |
| `DataIntegrityViolationException` | 이미 409 반환됨 → 정상 | — |
| `DistributedLockException` | 락 경합 → 재시도 안내 | — |
| 그 외 `NullPointerException` 등 | 코드 버그 | [3d] |

---

## 3. 조치

### 3a. DB 연결 고갈

```bash
# PostgreSQL 활성 연결 수
psql -h $DB_HOST -U careeros -c "SELECT count(*) FROM pg_stat_activity WHERE state='active';"

# 긴 쿼리 강제 종료 (10초 이상)
psql -h $DB_HOST -U careeros -c "
  SELECT pg_terminate_backend(pid)
  FROM pg_stat_activity
  WHERE state = 'active' AND query_start < NOW() - INTERVAL '10 seconds';"
```

HikariCP `maximumPoolSize` 설정 검토 (`application-prod.yml`).

### 3b. MongoDB 장애

MongoDB Atlas 콘솔 → Cluster 상태 확인.  
Atlas IP 제한 정책에 ECS NAT Gateway IP가 등록되어 있는지 확인.

### 3c. Redis 장애

```bash
# ElastiCache 헬스체크
redis-cli -h $REDIS_HOST ping

# 연결 불가 시 앱 재기동 (Redis 재연결 자동)
aws ecs update-service --cluster careeros --service careeros-app --force-new-deployment
```

### 3d. 코드 버그

traceId로 요청 추적:

```bash
aws logs filter-log-events \
  --log-group-name /ecs/careeros-app \
  --filter-pattern "traceId=<traceId>" \
  --query 'events[*].message'
```

---

## 4. 롤백

```bash
# 이전 이미지로 ECS 강제 롤백
aws ecs update-service \
  --cluster careeros \
  --service careeros-app \
  --task-definition careeros-app:<이전-revision번호> \
  --force-new-deployment
```

---

## 5. 사후 처리

1. 영향받은 요청 수 및 사용자 집계
2. 에러 근본 원인 코드 수정 + 테스트 추가
3. 알람 임계값 재검토

---

[◀ 이전](../decision-log/DL-002-event-listener-phase.ko.md) | [메인 인덱스](../../README.ko.md) | [다음 ▶](match-recalculation-backlog.ko.md)

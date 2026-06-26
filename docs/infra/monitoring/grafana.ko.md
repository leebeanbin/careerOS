# Prometheus & Grafana 모니터링

🌐 [English](./grafana.md) | **한국어**

CareerOS는 Spring Boot Actuator + Micrometer → Prometheus → Grafana 스택으로 운영 지표를 수집합니다.

---

## 수집 엔드포인트

```
GET /actuator/prometheus   → Prometheus scrape target
GET /actuator/health       → ALB 헬스체크
GET /actuator/info         → 배포 버전 정보
```

---

## 핵심 대시보드

### 1. Application Overview

| 패널 | PromQL |
|-------|--------|
| 초당 요청 수 | `rate(http_server_requests_seconds_count[1m])` |
| 평균 응답 시간 | `rate(http_server_requests_seconds_sum[1m]) / rate(http_server_requests_seconds_count[1m])` |
| 5xx 에러율 | `rate(http_server_requests_seconds_count{status=~"5.."}[1m])` |
| JVM Heap 사용률 | `jvm_memory_used_bytes{area="heap"} / jvm_memory_max_bytes{area="heap"}` |

### 2. Match Pipeline

| 패널 | PromQL |
|-------|--------|
| 매칭 계산 성공/실패 | `rate(careeros_match_calculation_total[5m])` |
| Redis 큐 적체 | `careeros_queue_depth{queue="match-recalculation"}` |
| Stale match 비율 | `careeros_match_stale_ratio` |

### 3. AI Call Monitoring

| 패널 | PromQL |
|-------|--------|
| AI 호출 레이턴시 p99 | `histogram_quantile(0.99, rate(careeros_ai_call_latency_seconds_bucket[5m]))` |
| AI 호출 실패율 | `rate(careeros_ai_call_total{status="failure"}[5m])` |

---

## 알람 설정

| 알람 | 조건 | 심각도 |
|------|------|--------|
| HighErrorRate | 5xx > 5% (5분) | P1 |
| SlowResponse | p99 > 3s (5분) | P2 |
| QueueBacklog | match queue depth > 100 (10분) | P2 |
| AICallFailure | AI 실패율 > 20% (5분) | P2 |
| MemoryHigh | Heap > 85% (10분) | P3 |

---

## 로컬 Grafana 접속

```bash
docker compose up grafana prometheus -d
# http://localhost:3000  (admin/admin)
```

대시보드 JSON: `infra/grafana/dashboards/` 폴더 임포트

---

[◀ 이전](logging-fields.ko.md) | [메인 인덱스](../../README.ko.md) | [다음 ▶](../../adr/ADR-001-postgresql-mongodb-hybrid.ko.md)

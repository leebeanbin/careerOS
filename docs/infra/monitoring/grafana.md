# Prometheus & Grafana Monitoring

🌐 **English** | [한국어](./grafana.ko.md)

CareerOS collects operational metrics using the Spring Boot Actuator + Micrometer → Prometheus → Grafana stack.

---

## Scrape Endpoint

```
GET /actuator/prometheus   → Prometheus scrape target
GET /actuator/health       → ALB health check
GET /actuator/info         → Deployment version info
```

---

## Key Dashboards

### 1. Application Overview

| Panel | PromQL |
|-------|--------|
| Requests Per Second | `rate(http_server_requests_seconds_count[1m])` |
| Average Response Time | `rate(http_server_requests_seconds_sum[1m]) / rate(http_server_requests_seconds_count[1m])` |
| 5xx Error Rate | `rate(http_server_requests_seconds_count{status=~"5.."}[1m])` |
| JVM Heap Usage | `jvm_memory_used_bytes{area="heap"} / jvm_memory_max_bytes{area="heap"}` |

### 2. Match Pipeline

| Panel | PromQL |
|-------|--------|
| Match Calculation Success/Failure | `rate(careeros_match_calculation_total[5m])` |
| Redis Queue Depth | `careeros_queue_depth{queue="match-recalculation"}` |
| Stale Match Ratio | `careeros_match_stale_ratio` |

### 3. AI Call Monitoring

| Panel | PromQL |
|-------|--------|
| AI Call Latency p99 | `histogram_quantile(0.99, rate(careeros_ai_call_latency_seconds_bucket[5m]))` |
| AI Call Failure Rate | `rate(careeros_ai_call_total{status="failure"}[5m])` |

---

## Alert Configurations

| Alert | Condition | Severity |
|------|------|--------|
| HighErrorRate | 5xx > 5% (5m) | P1 |
| SlowResponse | p99 > 3s (5m) | P2 |
| QueueBacklog | match queue depth > 100 (10m) | P2 |
| AICallFailure | AI failure rate > 20% (5m) | P2 |
| MemoryHigh | Heap > 85% (10m) | P3 |

---

## Local Grafana Access

```bash
docker compose up grafana prometheus -d
# http://localhost:3000  (admin/admin)
```

Dashboard JSON: Import from the `infra/grafana/dashboards/` folder.

---

[◀ Previous](logging-fields.md) | [Main Index](../../README.md) | [Next ▶](../../adr/ADR-001-postgresql-mongodb-hybrid.md)

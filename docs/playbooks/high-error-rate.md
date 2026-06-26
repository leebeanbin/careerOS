# Runbook: High 5xx Error Rate

🌐 **English** | [한국어](./high-error-rate.ko.md)

**Symptoms:** Grafana Alert — `HighErrorRate` triggered. 5xx error rate > 5% (based on a 5-minute window).

> [!WARNING]
> **5xx Error Rate Outage**: This runbook is used to quickly diagnose and recover from high 5xx error rate conditions on production servers. Before terminating active database queries, verify active connections and database CPU utilization.

---

## 1. Situation Assessment

```bash
# Get recent error logs
aws logs filter-log-events \
  --log-group-name /ecs/careeros-app \
  --filter-pattern "ERROR" \
  --start-time $(($(date +%s) - 300))000 \
  --query 'events[*].message' --output text | head -50

# Aggregate error paths (CloudWatch Insights)
# fields @timestamp, logger, message
# | filter level = "ERROR"
# | stats count() by logger
# | sort count desc
```

---

## 2. Root Cause Classification

| Error Pattern | Root Cause | Action |
|-----------|------|------|
| `HikariPool connection timeout` | DB connection pool exhaustion | [3a] |
| `MongoTimeoutException` | MongoDB connection failure | [3b] |
| `RedisConnectionException` | Redis connection failure | [3c] |
| `DataIntegrityViolationException` | Already returned 409 → Normal | — |
| `DistributedLockException` | Lock contention → Guide user to retry | — |
| Other `NullPointerException`, etc. | Code bug | [3d] |

---

## 3. Mitigation Actions

### 3a. DB Connection Pool Exhaustion

```bash
# PostgreSQL active connection count
psql -h $DB_HOST -U careeros -c "SELECT count(*) FROM pg_stat_activity WHERE state='active';"

# Force terminate long-running queries (older than 10 seconds)
psql -h $DB_HOST -U careeros -c "
  SELECT pg_terminate_backend(pid)
  FROM pg_stat_activity
  WHERE state = 'active' AND query_start < NOW() - INTERVAL '10 seconds';"
```

Review HikariCP `maximumPoolSize` configuration (`application-prod.yml`).

### 3b. MongoDB Failure

Check MongoDB Atlas Console → Cluster status.  
Verify that ECS NAT Gateway IP addresses are properly registered in the Atlas IP Access List (IP whitelist).

### 3c. Redis Failure

```bash
# ElastiCache health check
redis-cli -h $REDIS_HOST ping

# Force restart ECS tasks to trigger automatic Redis reconnection
aws ecs update-service --cluster careeros --service careeros-app --force-new-deployment
```

### 3d. Code Bug

Trace logs for the specific request using `traceId`:

```bash
aws logs filter-log-events \
  --log-group-name /ecs/careeros-app \
  --filter-pattern "traceId=<traceId>" \
  --query 'events[*].message'
```

---

## 4. Rollback

> [!CAUTION]
> **Data Loss Risk**: Before forcing an ECS service rollback, confirm entity schema backward compatibility and Flyway DDL migrations. If non-backwards-compatible schema changes have been committed to PostgreSQL/MongoDB, forcing a rollback may cause immediate application crashes or data corruption.

```bash
# Rollback ECS service to previous healthy task definition revision
aws ecs update-service \
  --cluster careeros \
  --service careeros-app \
  --task-definition careeros-app:<previous-revision-number> \
  --force-new-deployment
```

---

## 5. Post-Incident Follow-up

1. Aggregate total affected request count and count of unique impacted users.
2. Implement a fix for the root cause of the bug + add unit/integration tests.
3. Review and adjust alert thresholds if necessary.

---

[◀ Previous](../infra/monitoring/grafana.md) | [Main Index](../../README.md) | [Next ▶](match-recalculation-backlog.md)

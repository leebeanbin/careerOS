# Runbook: Match Recalculation Queue Backlog

🌐 **English** | [한국어](./match-recalculation-backlog.ko.md)

**Symptoms:** Match scores are not updating for minutes or tens of minutes. `careeros_queue_depth{queue="match-recalculation"}` continues to rise.

> [!WARNING]
> **Match Recalculation Delay Outage**: Large-scale resume updates or job synchronization bursts can block the recalculation queue. Since delayed processing halts match notification delivery, check ECS task states and Redis memory usage to confirm the consumer is operational.

---

## 1. Situation Assessment

```bash
# Check Redis queue length
redis-cli LLEN careeros:queue:match-recalculation

# Check Worker logs (recent 10 minutes)
aws logs tail /ecs/careeros-app --filter-pattern "MatchRecalculationWorker" --since 10m

# Check Worker task health
aws ecs describe-tasks --cluster careeros --tasks $(aws ecs list-tasks --cluster careeros --family match-recalculation-worker --query 'taskArns[0]' --output text)
```

---

## 2. Root Cause Classification

| Symptom | Root Cause |
|------|------|
| Queue increase + Worker logs normal | Worker is processing at 1 case/2s → Large-scale graph update burst. Temporary. |
| Worker ERROR repeating | AI API timeout or latency spike → [3a] |
| No Worker logs | Worker task down → [3b] |
| null jobId message in queue | Code bug → [3c] |

---

## 3. Mitigation Actions

### 3a. AI API Issues

```bash
# Check AI call failure rate
# Grafana: careeros_ai_call_total{status="failure"} rate

# Temporary: Scale down Worker to 0 to preserve queue
aws ecs update-service --cluster careeros --service match-recalculation-worker --desired-count 0

# Scale back up after verifying AI recovery
aws ecs update-service --cluster careeros --service match-recalculation-worker --desired-count 1
```

### 3b. Worker Task Down

```bash
# Force deployment to restart worker task
aws ecs update-service --cluster careeros --service match-recalculation-worker --force-new-deployment
```

### 3c. null jobId Messages (Bug)

Check messages moved to the DLQ, then purge them:

```bash
redis-cli LRANGE careeros:queue:match-recalculation:dlq 0 -1
redis-cli DEL careeros:queue:match-recalculation:dlq
```

---

## 4. Queue Emergency Purge (Caution)

> [!CAUTION]
> **Impact**: All pending match calculations in the queue will be lost.  
> Users' match scores will remain stale. Execute only after Senior engineer approval.

```bash
redis-cli DEL careeros:queue:match-recalculation
# A manual trigger for recalculation will be required afterward.
```

---

## 5. Post-Incident Follow-up

1. Review alert conditions and threshold limits.
2. Review improving the Worker's single-item-per-tick processing structure (refer to P3 TODO).
3. Aggregate the count of affected users and share it with the team.

---

[◀ Previous](high-error-rate.md) | [Main Index](../../README.md) | [Next ▶](github-sync-stuck.md)

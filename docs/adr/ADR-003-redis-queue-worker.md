# ADR-003: Redis Queue + @Scheduled Worker-Based Asynchronous Processing

🌐 **English** | [한국어](./ADR-003-redis-queue-worker.ko.md)

* **Status:** Accepted
* **Date:** 2025-11
* **Author(s):** leebeanbin

---

## Context & Problem Statement

Resume AI analysis, GitHub synchronization, job posting AI normalization, match score recalculation, and AI advisor report generation are all tasks that take anywhere from a few seconds to a few minutes. We need to process them asynchronously without blocking API request threads and without message loss.

We need to implement these 5 independent asynchronous pipelines in a consistent manner.

---

## Decision Drivers

* Asynchronous processing required to avoid API response delay.
* Redis is already included in the infrastructure for caching/locking — minimizes infrastructure addition cost.
* MVP stage — avoid operational overhead of Kafka cluster.
* Prevention of message loss when instances restart during processing (at-least-once).
* Independent consumption speed adjustment required per Worker (as tasks have varying processing times).

---

## Considered Options

1. **Spring @Async + Memory Queue** — ThreadPoolTaskExecutor-based.
2. **Kafka** — Distributed message streaming.
3. **RabbitMQ** — AMQP message broker.
4. **Redis RPOPLPUSH + @Scheduled Worker** ← Selected

---

## Decision Outcome

Chosen Option: **Option 4**.

For each asynchronous task, configure one Redis List queue and one `@Scheduled` Worker as a pair.

```
Event Listener (AFTER_COMMIT)
  → LPUSH queue:{domain} {payload, traceId, userId}

@Scheduled Worker (fixedDelay)
  → RPOPLPUSH queue:{domain} queue:{domain}:inflight  ← guarantees at-least-once
  → Success: LREM :inflight (ack)
  → Failure: LREM :inflight + LPUSH queue:{domain}:dlq (nack)
```

**Actual Implementation (`RedisQueueConsumer`):**
- `poll()`: `RPOPLPUSH` — atomically moves message to inflight list and returns it.
- `ack()`: removes message from inflight list.
- `nack()`: removes from inflight and appends to DLQ (`queue:{domain}:dlq`).

**5 Pipelines:**

| Worker | Queue | fixedDelay |
|--------|-----|-----------|
| ResumeAnalysisWorker | queue:resume-analysis | 1000ms |
| GithubSyncWorker | queue:github-sync | 1000ms |
| JobNormalizationWorker | queue:job-normalization | 500ms |
| MatchRecalculationWorker | queue:match-recalculation | 2000ms |
| AdvisorReportWorker | queue:advisor-report | - |

**MDC traceId propagation:** Event listener → serialized into queue message → restored by Worker → trace HTTP request in logs.

### Consequences

* **Positive:**
  - Handle cache + queue + locks all with a single Redis infrastructure.
  - Guarantee at-least-once processing via `RPOPLPUSH` (recovery of inflight messages on restart).
  - DLQ routing on `nack` -> isolate permanently failed messages.
  - Can independently adjust fixedDelay per Worker.
* **Negative/Trade-offs:**
  - Lacks partitioning/consumer groups unlike Kafka -> difficult horizontal scaling of Workers.
  - Worker duplicate execution possible in multi-instance environment (requires idempotent design).
  - Manual implementation required for monitoring inflight messages.
  - Consider migrating to Kafka if traffic spikes (backward-compatible by changing queue key names).

---

## Options Comparison Matrix

| Criteria | @Async Memory | Kafka | RabbitMQ | Redis Queue |
|---|---|---|---|---|
| **Additional Infrastructure** | ❌ None | ✅ Cluster required | ✅ Broker required | ❌ Existing Redis |
| **at-least-once** | ❌ | ✅ | ✅ | ✅ (RPOPLPUSH) |
| **DLQ** | ❌ | ✅ | ✅ | ✅ (:dlq suffix) |
| **Horizontal Scaling** | Difficult | ✅ Partitions | ✅ | Limited |
| **Operational Complexity** | Low | High | Medium | Low |
| **MVP Suitability** | ⚠️ Lost on restart | ⚠️ Excessive | Medium | ✅ |

---

[◀ Previous](ADR-002-jwt-redis-token.md) | [Main Index](../../README.md) | [Next ▶](ADR-004-ai-provider-abstraction.md)

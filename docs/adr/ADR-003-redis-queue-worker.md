# ADR-003: Redis Queue + @Scheduled Worker-Based Asynchronous Processing

🌐 **English** | [한국어](./ADR-003-redis-queue-worker.ko.md)

* **Status:** Accepted
* **Date:** 2025-11
* **Author(s):** leebeanbin

---

## Context & Problem Statement

Resume AI analysis, GitHub synchronization, job AI normalization, match score recalculation, and advisor report generation are all tasks that take several seconds to minutes. They must be processed asynchronously, without blocking the API request threads, and without message loss.

> [!NOTE]
> Synchronous (blocking) handling for long-running workflows causes client connection timeouts and thread pool starvation. Decoupling the client response from the actual domain work via asynchronous queueing is critical for service reliability.

Five independent asynchronous pipelines need to be implemented in a consistent manner.

---

## Decision Drivers

* Process asynchronously without introducing API response latency.
* Redis is already included in the infrastructure for caching and locking — minimizes additional infrastructure adoption costs.
* MVP stage — Avoid operational overhead of running a Kafka cluster.
* Prevent message loss if an instance restarts during processing (at-least-once).
* Need to adjust consumption rates independently per Worker (processing times vary by task).

---

## Considered Options

1. **Spring @Async + In-Memory Queue** — ThreadPoolTaskExecutor based.
2. **Kafka** — Distributed message streaming.
3. **RabbitMQ** — AMQP message broker.
4. **Redis RPOPLPUSH + @Scheduled Worker** ← Selected

---

## Decision Outcome

Chosen Option: **Option 4**.

For each asynchronous task, configure one Redis List queue paired with one `@Scheduled` Worker.

```
Event Listener (AFTER_COMMIT)
  → LPUSH queue:{domain} {payload, traceId, userId}

@Scheduled Worker (fixedDelay)
  → RPOPLPUSH queue:{domain} queue:{domain}:inflight  ← Guarantees at-least-once
  → Success: LREM :inflight (ack)
  → Failure: LREM :inflight + LPUSH queue:{domain}:dlq (nack)
```

**Actual Implementation (`RedisQueueConsumer`):**
- `poll()`: `RPOPLPUSH` — Atomically moves the message to the inflight list and returns it.
- `ack()`: Removes the message from the inflight list.
- `nack()`: Removes from inflight and adds to DLQ (`queue:{domain}:dlq`).

> [!IMPORTANT]
> **In-flight Message Stuck Detection**: If a consumer crashes during execution, messages can get stuck indefinitely in the `inflight` list. Queue length alerts should be set up, and operations should refer to the [GitHub Sync Stuck Runbook](../playbooks/github-sync-stuck.md) for manual reconciliation instructions.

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

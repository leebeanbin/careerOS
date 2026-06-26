# ADR-005: Spring ApplicationEvent-Based Domain Decoupling

🌐 **English** | [한국어](./ADR-005-spring-application-event.ko.md)

* **Status:** Accepted
* **Date:** 2025-11
* **Author(s):** leebeanbin

---

## Context & Problem Statement

CareerOS consists of 14 domains coexisting in a single application. Chain operations, such as resume upload (resume) → AI analysis queueing → candidate graph update (candidate) → match recalculation (match), occur across domain boundaries.

If domain services inject and call each other directly:
- Circular dependencies easily occur.
- Core database transactions become unnecessarily long (prolonging connection holding).
- A change in one service causes compilation errors across cascading domains.

---

## Decision Drivers

* Prohibit direct dependencies between domains (maintain unidirectional dependency flow).
* Queue asynchronously after transaction commit — minimize HTTP response latency.
* Apply a consistent event pattern across all 14 domains.
* Guarantee at-least-once processing without event loss (in conjunction with Redis queues).

---

## Considered Options

1. **Direct Domain Service Injection** — ServiceA → ServiceB.method()
2. **External Message Broker (Kafka/RabbitMQ)** — Decouple domains via message queues.
3. **Spring ApplicationEvent + @TransactionalEventListener** ← Selected

---

## Decision Outcome

Chosen Option: **Option 3**.

Each domain only publishes its own event (`XxxEvent`), and subscription is handled by `XxxEventListener`. The listener asynchronously enqueues the message to the Redis queue **after** the transaction commits.

**Pattern Structure:**
```
domain/{domain}/event/
  XxxEvent           ← record type (traceId, userId, entityId)
  XxxEventListener   ← @TransactionalEventListener + @Async
```

**Actual Implementation (ResumeEventListener):**
```java
@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
@Async("eventExecutor")
public void onResumeUploaded(ResumeUploadedEvent event) {
    redisQueueConsumer.enqueue(queueKey,
        objectMapper.writeValueAsString(new ResumeAnalysisMessage(
            event.traceId(), event.userId(), event.resumeId())));
}
```

**5 Event Listeners:**

| Domain | Listener | Publisher |
|--------|--------|---------|
| resume | ResumeEventListener | ResumeServiceImpl |
| github | GithubEventListener | GithubServiceImpl |
| job | JobEmbeddingEventListener | JobNormalizationServiceImpl |
| candidate | CandidateEventListener | ResumeAnalysisServiceImpl, GithubAnalysisServiceImpl |
| audit | AuditEventListener | All Domains |

**Reason for Choosing `TransactionPhase.AFTER_COMMIT`:**
- In `BEFORE_COMMIT`, event processing failure would cause the original transaction to roll back (undesirable behavior).
- No need for `AFTER_ROLLBACK` handling — do not enqueue events for rolled-back entities.

> [!IMPORTANT]
> **Transaction Phase Selection (AFTER_COMMIT)**: Specifying `TransactionPhase.AFTER_COMMIT` ensures that subsequent asynchronous tasks are only queued after database persistence is fully finalized. This stops background processing loops for transactions that were ultimately rolled back.

**traceId Propagation:** `XxxEvent` contains the MDC traceId as a field → serialized into queue message → restored by Worker.

### Consequences

* **Positive:**
  - No direct dependencies between domain services — 14 domains communicate solely via events.
  - Queueing occurs asynchronously after the original transaction commits → no impact on HTTP response.
  - Combines with Redis queue to guarantee at-least-once processing (see ADR-003).
  - traceId enables end-to-end log tracing from HTTP request to Worker processing.
* **Negative/Trade-offs:**
  - If event serialization fails, only `log.error` is logged and the message is lost (no retries).
  - `@Async` exceptions do not propagate upward, requiring separate monitoring.
  - Event flow is not visible through simple code traversal (makes IDE navigation harder).

> [!WARNING]
> **Transaction Context Loss in @Async listeners**: Methods annotated with `@Async` execute in a separate thread pool. This means the listener does not inherit the transaction context of the publisher. To query or update databases within a listener, mark the method with `@Transactional` explicitly.

---

## Options Comparison Matrix

| Criteria | Direct Injection | External Broker | Spring ApplicationEvent |
|---|---|---|---|
| **Domain Decoupling** | ❌ | ✅ | ✅ |
| **Transaction Isolation** | ❌ Same TX | ✅ | ✅ AFTER_COMMIT |
| **Additional Infrastructure** | ❌ None | ✅ Required | ❌ None |
| **at-least-once** | — | ✅ | ✅ (integrated with Redis Queue) |
| **Implementation Complexity** | Low | High | Low |

---

[◀ Previous](ADR-004-ai-provider-abstraction.md) | [Main Index](../../README.md) | [Next ▶](ADR-006-modular-monolith.md)

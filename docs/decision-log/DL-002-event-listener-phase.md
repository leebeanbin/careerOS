# DL-002: Choice of Transaction Phase for Domain Event Listeners

🌐 **English** | [한국어](./DL-002-event-listener-phase.ko.md)

* **Date:** 2026-06  
* **Status:** Decided

---

## Decision

Unify Spring domain event listeners to use `@TransactionalEventListener` instead of `@EventListener`, selecting the transaction phase based on the following rules:

- **Successful Post-Processing** (cache invalidation, queue enqueueing, audit logging) → `AFTER_COMMIT`
- **Failure Audit Recording** (analysis failures, sync errors) → `AFTER_ROLLBACK`

---

## Background

`@EventListener` executes **immediately within the active transaction**. This causes the following issues:

1. If the transaction rolls back after the event handler runs, the **side effects (cache invalidation, queue enqueue) have already been applied**.
2. Cache invalidation followed by rollback → cache is cleared, but database changes are rolled back (violates data consistency).
3. Queue enqueue followed by rollback → the Worker attempts to process non-existent data.

Using `AFTER_COMMIT` ensures that the event handler executes only after the transaction has successfully committed.

---

## Why Use AFTER_ROLLBACK

`ResumeAnalysisFailedEvent` needs to record audit logs **after** the analysis transaction rolls back.  
If `AFTER_COMMIT` was used, the event handler itself would not execute upon rollback, resulting in missing failure records.

> [!WARNING]
> **2026-07 correction**: this premise didn't match the actual code. `ResumeAnalysisServiceImpl.analyze()` catches failures, persists `resume.markFailed()`, and **commits normally** — there is no rollback path for this event. As a result, while `AuditEventListener.onResumeAnalysisFailed` was `AFTER_ROLLBACK`, **the audit record was never written, not once** (confirmed via live testing). Fixed to `AFTER_COMMIT`. The general rule ("failure audit → AFTER_ROLLBACK") still holds elsewhere, but applying it here without verifying how the publisher actually ends its transaction (commit vs. rollback) was the mistake. Always check the publisher's actual transaction outcome before picking a listener phase.

---

## Scope of Modification

- `domain/audit/event/AuditEventListener.java`
- `domain/candidate/event/CandidateEventListener.java`
- `domain/job/event/JobEventListener.java`
- `domain/match/event/MatchEventListener.java`

---

[◀ Previous](DL-001-cursor-pagination.md) | [Main Index](../../README.md) | [Next ▶](DL-003-branch-scoped-few-shot-memory.md)

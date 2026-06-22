# Notification Domain

## Purpose

Deliver in-app career event notifications to users.

## Notification Types

| Type | Trigger Event |
|---|---|
| STRONG_MATCH_FOUND | StrongMatchFoundEvent |
| RESUME_ANALYSIS_FAILED | ResumeAnalysisFailedEvent |
| GITHUB_SYNC_FAILED | GithubSyncFailedEvent |
| WEEKLY_REPORT_READY | AdvisorReportGeneratedEvent (weekly) |
| NEW_APPLY_NOW_RECOMMENDATION | AdvisorReportGeneratedEvent (applyNow > 0) |

## Flow

```text
Domain event (e.g., StrongMatchFoundEvent)
  -> NotificationEventListener (AFTER_COMMIT)
  -> NotificationService.createNotification(userId, type, metadata)
  -> save Notification(userId, type, read=false)

GET /api/v1/notifications
  -> NotificationService.list(userId, cursor, size)
  -> return unread-first, cursor-paginated

PATCH /api/v1/notifications/{notificationId}/read
  -> NotificationService.markRead(userId, notificationId)
```

## MVP Scope

- In-app only (MongoDB persistence).
- Push/email delivery: deferred to later phase.
- No batch digest or aggregation in MVP — one notification per event.

## Rules

- `NotificationEventListener` must catch all exceptions and never rethrow (event listener policy).
- A notification belongs to exactly one user — enforce in `NotificationService` with userId check.
- Soft delete is acceptable (mark `deleted=true`) — do not hard delete without user consent.

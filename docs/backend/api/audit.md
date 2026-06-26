# Audit API Reference

🌐 **English** | [한국어](./audit.ko.md)

Base URL: `/api/v1/audit`

---

## AI Call History

| Method | Endpoint | Status | Auth | Description |
|--------|----------|--------|------|-------------|
| GET | `/ai-calls` | 200 | ADMIN | Get list of AI calls (cursor-paginated). Query: `userId, provider, status, cursor, size` |
| GET | `/ai-calls/{callId}` | 200 | ADMIN | Get specific details for an AI call |

### AiCallHistoryItem

```json
{
  "callId": "call-uuid",
  "userId": 1,
  "provider": "BEANLLM",
  "model": "beanllm-v2",
  "purpose": "RESUME_ANALYSIS",
  "status": "SUCCESS",
  "inputTokens": 1200,
  "outputTokens": 450,
  "latencyMs": 3200,
  "calledAt": "2026-06-25T12:00:00Z"
}
```

---

## Domain Event Log

| Method | Endpoint | Status | Auth | Description |
|--------|----------|--------|------|-------------|
| GET | `/events` | 200 | ADMIN | List domain event audit logs. Query: `userId, eventType, from, to, cursor, size` |

### AuditEventItem

```json
{
  "eventId": "evt-uuid",
  "userId": 1,
  "eventType": "GITHUB_SYNCED",
  "status": "SUCCESS",
  "metadata": { "syncId": "sync-uuid", "analyzedCount": 12 },
  "occurredAt": "2026-06-25T08:01:45Z"
}
```

### Registered Events

| eventType | Log Timing | Failure Events Logged |
|-----------|---------|---------|
| `GITHUB_SYNCED` | AFTER_COMMIT | — |
| `JOB_NORMALIZED` | AFTER_COMMIT | — |
| `MATCH_CALCULATED` | AFTER_COMMIT | — |
| `RESUME_ANALYSIS_FAILED` | AFTER_ROLLBACK | ✓ |

Failure events (`AFTER_ROLLBACK`) are logged in a separate database transaction after the main business transaction rolls back.

---

[◀ Previous (Standard Taxonomy API Reference)](taxonomy.md) | [Next (Frontend Index Spec) ▶](../../frontend/README.md)

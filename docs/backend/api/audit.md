# Audit API Reference

Base URL: `/api/v1/audit`

---

## AI Call History

| Method | Endpoint | Status | Auth | Description |
|--------|----------|--------|------|-------------|
| GET | `/ai-calls` | 200 | ADMIN | AI 호출 이력 목록 (커서). Query: `userId, provider, status, cursor, size` |
| GET | `/ai-calls/{callId}` | 200 | ADMIN | AI 호출 단건 상세 |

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
| GET | `/events` | 200 | ADMIN | 도메인 이벤트 감사 로그. Query: `userId, eventType, from, to, cursor, size` |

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

### 기록되는 이벤트

| eventType | 기록 시점 | 실패 이벤트 |
|-----------|---------|---------|
| `GITHUB_SYNCED` | AFTER_COMMIT | — |
| `JOB_NORMALIZED` | AFTER_COMMIT | — |
| `MATCH_CALCULATED` | AFTER_COMMIT | — |
| `RESUME_ANALYSIS_FAILED` | AFTER_ROLLBACK | ✓ |

실패 이벤트(`AFTER_ROLLBACK`)는 트랜잭션 롤백 후 별도 트랜잭션으로 기록됩니다.

---

> Full flow: [wiki/backend/audit.md](../../../wiki/backend/audit.md)

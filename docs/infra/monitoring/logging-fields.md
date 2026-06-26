# Structured Log Fields

🌐 **English** | [한국어](./logging-fields.ko.md)

CareerOS outputs structured logs using Logback + JSON encoder. All logs are forwarded from CloudWatch Logs to Grafana Loki.

---

## Common Fields

MDC fields included in all logs:

| Field | Type | Description | Example |
|------|------|------|------|
| `traceId` | string | Request trace ID (UUID) | `"a1b2c3d4-..."` |
| `userId` | number | Authenticated user ID (null if unauthenticated) | `42` |
| `level` | string | Log level | `"INFO"` |
| `logger` | string | Logger class name | `"com.careeros.domain.match.service.MatchServiceImpl"` |
| `thread` | string | Thread name | `"eventExecutor-1"` |
| `timestamp` | ISO-8601 | Log generation time | `"2026-06-25T12:00:00.123Z"` |

---

## traceId Propagation Path

```
HTTP Request
  └── JwtAuthenticationFilter → MDC.put("traceId", UUID)
        └── @TransactionalEventListener (eventExecutor thread)
              └── Redis Queue Worker (scheduledExecutor thread)
```

When executing `@Async` operations, the MDC is propagated via a `TaskDecorator`.

---

## Domain-Specific Key Logs

### Match Pipeline

```json
{ "traceId": "...", "userId": 1, "level": "DEBUG",
  "message": "Match calculated: userId=1 jobId=job-xyz score=87.4" }

{ "traceId": "...", "userId": 1, "level": "WARN",
  "message": "Match calculation failed: userId=1 jobId=job-xyz",
  "exception": "..." }
```

### GitHub Sync

```json
{ "traceId": "...", "userId": 1, "level": "INFO",
  "message": "GitHub sync completed: syncId=sync-uuid analyzedCount=12 skippedCount=3" }
```

### Security

```json
{ "traceId": "...", "level": "WARN",
  "message": "Access denied: ip=192.168.1.1 path=/api/v1/admin" }

{ "traceId": "...", "level": "WARN",
  "message": "Data integrity violation - traceId=... (duplicate key)" }
```

---

## CloudWatch Logs Insights Query Examples

```
# Match calculation failure for a specific user
fields @timestamp, message, exception
| filter userId = 42 and message like "Match calculation failed"
| sort @timestamp desc
| limit 20

# Extract recent 5xx error traceIds
fields @timestamp, traceId, message
| filter level = "ERROR"
| sort @timestamp desc
| limit 50
```

---

[◀ Previous](../deployment/docker-compose.md) | [Main Index](../../README.md) | [Next ▶](grafana.md)

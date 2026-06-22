# CareerOS Observability and Logging Specification v1.0

This document defines error logging, structured logging, MDC propagation, health checks, metrics, alerting, and sensitive data policy.

---

## 1. Logging Stack

MVP:

```text
SLF4J + Logback
Structured JSON logs in production (logstash-logback-encoder or equivalent)
Spring Boot Actuator for health and metrics endpoints
Micrometer for metric collection
```

Optional for later:

```text
Grafana + Loki for log aggregation
Prometheus + Grafana for metrics dashboards
Sentry or equivalent for error alerting
```

---

## 2. Log Format

### Development (local)

Plain text is acceptable.

### Production

All logs must be JSON with these fields:

```json
{
  "timestamp": "2026-06-17T13:00:00.000+09:00",
  "level": "ERROR",
  "logger": "com.careeros.domain.job.service.JobServiceImpl",
  "message": "Job normalization failed",
  "traceId": "trace_abc123",
  "userId": 42,
  "jobId": "job_001",
  "source": "GREENHOUSE",
  "errorCode": "JOB_NORMALIZATION_FAILED",
  "exception": "com.careeros.global.exception.DomainException"
}
```

Mandatory context fields per log call:

| Context | Required when |
|---|---|
| `traceId` | Always |
| `userId` | Any user-scoped operation |
| `jobId` | Any job-scoped operation |
| `source` | Any collection operation |
| `resumeId` | Any resume-scoped operation |
| `errorCode` | ERROR level logs |
| `useCase` | Any AI call log entry |
| `model` | Any AI call log entry |
| `inputTokens` | AI call completion log (when available) |
| `outputTokens` | AI call completion log (when available) |
| `aiDurationMs` | AI call completion log |

---

## 3. MDC (Mapped Diagnostic Context) Propagation

Use MDC to carry `traceId` and `userId` through the request thread.

### HTTP requests

`JwtAuthenticationFilter` must set:

```java
MDC.put("traceId", UUID.randomUUID().toString());
MDC.put("userId", String.valueOf(userId));
```

Clear MDC after response:

```java
MDC.clear();
```

### Async workers

When a queue message is consumed, the worker must restore MDC from the message payload:

```java
MDC.put("traceId", message.traceId());
MDC.put("userId", String.valueOf(message.userId()));
```

Enqueue helper must attach current MDC context to the message.

### Event listeners

`@TransactionalEventListener` methods should restore MDC from the event if the event carries traceId.

---

## 4. LoggingAspect

`global/aop/LoggingAspect.java` applies to `@Service` classes.

Log on entry:

```text
[ENTER] {className}.{methodName} - traceId={traceId}
```

Log on exit:

```text
[EXIT] {className}.{methodName} - traceId={traceId} - elapsed={ms}ms
```

Log on exception:

```text
[ERROR] {className}.{methodName} - traceId={traceId} - errorCode={code} - message={msg}
```

Rules:
- Do not log method arguments that may contain PII or secrets.
- Do not log full resume text.
- Log argument count or type labels when needed for debugging, not values.
- `@Around` on `com.careeros.domain.*.service.*ServiceImpl`.

---

## 5. Error Logging Policy

### DomainException

`GlobalExceptionHandler` must log at `WARN` level for known domain errors (4xx):

```java
log.warn("[{}] {} - traceId={}", errorCode.getCode(), errorCode.getMessage(), traceId);
```

Do not log stack trace for known business errors.

### Unexpected Exception

`GlobalExceptionHandler` must log at `ERROR` level with full stack trace:

```java
log.error("Unexpected error - traceId={}", traceId, e);
```

### External API Failure

Log at `ERROR` with structured context:

```java
log.error("[{}] External API failed - source={}, url={}, status={}, traceId={}",
    ErrorCode.EXTERNAL_API_FAILED.getCode(), source, url, status, traceId, e);
```

### AI Call Failure

Log at `ERROR` with:

```java
log.error("[{}] AI call failed - useCase={}, model={}, errorType={}, traceId={}",
    ErrorCode.AI_CALL_FAILED.getCode(), useCase, model, errorType, traceId, e);
```

AI failure logging must capture:
- Use case (resume extraction, job normalization, advisor report)
- Model name
- Failure type (TIMEOUT, RATE_LIMIT, INVALID_JSON, SCHEMA_VALIDATION_FAILED)
- Token usage when available

### Event Listener Failure

Always catch-and-log in event listeners. Never re-throw. Example:

```java
try {
    redisAdvisorCacheRepository.invalidate(event.getUserId());
} catch (Exception e) {
    log.error("[{}] Advisor cache invalidation failed - userId={}, traceId={}",
        ErrorCode.REDIS_SYNC_ERROR.getCode(), event.getUserId(), traceId, e);
}
```

---

## 6. Metrics

Use Micrometer with these named metrics:

### Collector

```text
careeros.collector.run.total          tags: source, status(success|failed|partial)
careeros.collector.jobs.collected     tags: source
careeros.collector.run.duration       tags: source
```

### Normalization

```text
careeros.normalization.total          tags: status(success|needs_review|failed)
careeros.normalization.duration
```

### Matching

```text
careeros.match.calculation.total           tags: result(success|failed), trigger(graph_updated|job_normalized|manual)
careeros.match.calculation.duration        tags: trigger
careeros.match.recalculation.total         tags: result   — stale-match recalculation jobs only
careeros.match.recalculation.duration              — p99 alert threshold: 5 s (see §9)
careeros.match.queue.depth                         — number of pending recalculation messages
```

### AI

```text
careeros.ai.call.total                tags: useCase, model, result(success|failed)
careeros.ai.call.duration             tags: useCase, model
careeros.ai.call.tokens               tags: useCase, model, type(input|output)
```

### Worker queue depth

Each async worker must expose a queue-depth gauge and a per-message processing timer:

```text
careeros.worker.queue.depth            tags: worker(advisor_report|match_recalculation|collection)
careeros.worker.processing.duration    tags: worker, result(success|failed)
```

These two metrics enable alerting when queues back up independently of throughput metrics.

### Advisor

```text
careeros.advisor.generation.total     tags: type(ai|rule_based), result(success|failed)
careeros.advisor.generation.duration  tags: type(ai|rule_based)
careeros.advisor.cache.hit.total
careeros.advisor.cache.miss.total
```

### Resume analysis

```text
careeros.resume.analysis.total        tags: status
careeros.resume.extraction.quality    tags: quality(good|low_text|ocr_required|failed)
```

---

## 7. Spring Boot Actuator Endpoints

Required in production:

```yaml
management:
  endpoints:
    web:
      exposure:
        include: health, info, metrics, prometheus
  endpoint:
    health:
      show-details: when-authorized
```

Custom health indicator:

```text
MongoHealthIndicator    — checks MongoDB connection
RedisHealthIndicator    — checks Redis connection
AiProviderHealthIndicator — checks AI provider reachability (warn-only)
```

Health endpoint must not return 503 when AI provider is unavailable, only DEGRADED.

---

## 8. Sensitive Data Policy

### Must never appear in logs

```text
Resume full text
OAuth access tokens
JWT tokens
Passwords or password hashes
Email addresses (except in audit logs with explicit consent)
GitHub personal access tokens
AI API keys
```

### Must be masked

When logging user-related context, log userId (numeric) not email.

When logging file operations, log fileKey path not file content.

### Masking in GlobalExceptionHandler

Strip sensitive fields from `details` map before logging or returning in error response.

---

## 9. Alerting Thresholds (MVP baseline)

These should be configured when moving to a real monitoring stack.

| Metric | Alert when |
|---|---|
| AI call failure rate | > 10% over 5 minutes |
| Collector run failures | 3 consecutive failures for any source |
| Match calculation duration | p99 > 5 seconds |
| Resume analysis failure rate | > 20% over 15 minutes |
| Redis cache unavailable | any health check failure |
| MongoDB unavailable | any health check failure |

---

## 10. Correlation ID (traceId) Design

`traceId` is:
- Generated at `JwtAuthenticationFilter` entry for HTTP requests.
- Attached to queue messages when enqueuing async work.
- Logged in every service method via MDC.
- Returned in **every** API response body (both success and error) via `ApiResponse.traceId`.
- This allows clients to correlate support requests to server logs by traceId.

Format: UUID v4.

Future: Replace with OpenTelemetry trace ID when distributed tracing is added.

---

## 11. AiCallHistory Audit

Every AI call must be recorded in `domain/audit/entity/AiCallHistory.java`:

```json
{
  "traceId": "string",
  "userId": 1,
  "useCase": "RESUME_EXTRACTION",
  "model": "gpt-4o-mini",
  "inputTokens": 1200,
  "outputTokens": 400,
  "durationMs": 2300,
  "result": "SUCCESS",
  "failureType": null,
  "createdAt": "2026-06-17T13:00:00"
}
```

This enables cost tracking and debugging without replaying raw AI responses.

---

## 12. Structured Log Fields per Domain Event

Each domain event that is observed by an `@TransactionalEventListener` must produce a structured log entry at `INFO` level. Required fields beyond the base log format:

| Event | Additional fields |
|---|---|
| `CandidateGraphUpdatedEvent` | `userId`, `candidateGraphVersion`, `triggerSource` |
| `JobNormalizedEvent` | `jobId`, `source`, `contentHash` |
| `MatchCalculatedEvent` | `userId`, `jobId`, `score`, `result(strong|normal|weak)`, `trigger` |
| `StrongMatchFoundEvent` | `userId`, `jobId`, `score` |
| `AdvisorReportGeneratedEvent` | `userId`, `reportId`, `reportType(ai|rule_based)` |
| `CollectionRunCompletedEvent` | `source`, `status(success|failed|partial)`, `jobsCollected`, `durationMs` |
| `ResumeAnalysisCompletedEvent` | `userId`, `resumeId`, `extractionQuality` |

Log message template (INFO):

```text
[EVENT] {EventClassName} processed - traceId={traceId} - {additionalFields}
```

Failures inside event listeners must be logged at ERROR (see §5 Event Listener Failure) and must not propagate.

---

## 13. traceId in Every API Response

`traceId` must appear in **every** API response body — both success and error — via `ApiResponse<T>`:

```json
// Success
{
  "status": "SUCCESS",
  "code": "S000",
  "message": "요청이 처리되었습니다.",
  "data": { "resumeId": "resume_001" },
  "traceId": "550e8400-e29b-41d4-a716-446655440000"
}

// Error
{
  "status": "ERROR",
  "code": "C002",
  "message": "이력서를 찾을 수 없습니다.",
  "data": null,
  "traceId": "550e8400-e29b-41d4-a716-446655440000"
}
```

Rules:
- `traceId` is never null in a response. If MDC has no traceId (e.g., unauthenticated health-check path), use a generated UUID.
- `GlobalExceptionHandler` must populate `traceId` from `MDC.get("traceId")` in error responses.
- `ApiResponse` wrapper must include `traceId` in the serialised JSON — do not rely on a response header alone.
- This allows clients and support to correlate a specific request to server log lines without any server-side search by userId.

---

## 14. LoggingAspect Exclusions

Do not apply `LoggingAspect` to:

```text
Repository classes — too noisy, covered by query logs
Event listeners — async context is different
DataInitializer — startup only
HealthIndicators
```

Apply only to `*ServiceImpl` classes.

---

## 15. Implementation Checklist

```text
[ ] Add logstash-logback-encoder dependency
[ ] Configure JSON logging profile in application-prod.yml
[ ] Implement JwtAuthenticationFilter MDC setup (traceId, userId) and clear in finally block
[ ] Implement LoggingAspect with entry/exit/error logging — arg count only, no PII
[ ] Add traceId to ApiResponse<T> serialization — never null (fallback: UUID.randomUUID())
[ ] Add structured error logging in GlobalExceptionHandler (WARN for DomainException, ERROR for others)
[ ] Add AiCallHistory entity and MongoAiCallHistoryRepository (spec 08 §12)
[ ] Register Micrometer @Timed metrics in JobCollectionServiceImpl and MatchCalculator (spec 06 §11)
[ ] Add custom health indicators: MongoHealthIndicator, RedisHealthIndicator, AiProviderHealthIndicator
[ ] Verify no PII in logs with a log scrub test (spec 06 §11, M10 test)
[ ] Configure Actuator endpoints: /actuator/health (public), /actuator/metrics (IP restricted)
[ ] Add queue-depth gauge and per-message processing timer for each worker (§6)
[ ] Document log retention policy
```

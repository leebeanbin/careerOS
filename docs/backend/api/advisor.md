# Advisor API Reference

🌐 **English** | [한국어](./advisor.ko.md)

Base URL: `/api/v1/advisor`

---

## Report Endpoints

| Method | Endpoint | Status | Auth | Description |
|--------|----------|--------|------|-------------|
| POST | `/report` | 202 | USER | Trigger AI Career Diagnosis Report. Body: `{reason?: string}`. Prevent duplicate concurrent requests via a short distributed lock (5s). |
| GET | `/report/latest` | 200 | USER | Get the most recent report |
| GET | `/report/history` | 200 | USER | List all previously generated reports (ordered by most recent) |

### TriggerResponse

```json
{
  "reportId": "report-uuid",
  "status": "QUEUED",
  "estimatedSeconds": 30
}
```

### ReportResponse

```json
{
  "reportId": "report-uuid",
  "status": "COMPLETED",
  "summary": "Excellent fit for Python Backend Engineer roles.",
  "strengths": ["Rich experience with FastAPI", "PostgreSQL query optimization"],
  "gaps": ["Lacks cloud infrastructure experience (AWS/GCP)"],
  "recommendations": [
    { "type": "SKILL", "content": "Learn AWS Solutions Architect Essentials" },
    { "type": "JOB", "jobId": "job-xxx", "content": "Backend Engineer @ Acme Corp (87% Match)" }
  ],
  "generatedAt": "2026-06-25T12:00:00Z",
  "generatedBy": "BEANLLM_V2"
}
```

### Report Status Lifecycle

```
QUEUED → GENERATING → COMPLETED
                   ↘ FAILED
```

---

## Design Notes

- Report generation triggers heavy AI model invocations. To avoid excessive resource consumption, **duplicate concurrent requests for the same user are blocked via distributed locks**.
- The background Worker consumes requests from the Redis queue and invokes the AI API.
- Upon completion, `AdvisorReportCompletedEvent` is published, triggering the Notification domain to push alerts.

---

[◀ Previous (Matching API Reference)](match.md) | [Next (Notification API Reference) ▶](notification.md)

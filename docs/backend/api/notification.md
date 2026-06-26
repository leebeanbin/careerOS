# Notification API Reference

🌐 **English** | [한국어](./notification.ko.md)

Base URL: `/api/v1/notifications`

---

## Endpoints

| Method | Endpoint | Status | Auth | Description |
|--------|----------|--------|------|-------------|
| GET | `/` | 200 | USER | Get list of notifications (cursor-paginated). Query: `cursor, size, unreadOnly` |
| PATCH | `/{notificationId}/read` | 200 | USER | Mark a specific notification as read |
| PATCH | `/read-all` | 200 | USER | Mark all notifications as read |
| DELETE | `/{notificationId}` | 204 | USER | Delete a specific notification |
| GET | `/unread-count` | 200 | USER | Retrieve total count of unread notifications |

### NotificationItem

```json
{
  "notificationId": "notif-uuid",
  "type": "STRONG_MATCH_FOUND",
  "title": "Strong Match Found!",
  "body": "You have an 87% match with the Backend Engineer @ Acme Corp listing.",
  "read": false,
  "payload": { "matchId": "match-uuid", "jobId": "job-uuid" },
  "createdAt": "2026-06-25T12:00:00Z"
}
```

### Notification Types

| Type | Trigger Condition |
|------|---------|
| `STRONG_MATCH_FOUND` | Score exceeds 85% on calculation |
| `GITHUB_SYNC_COMPLETED` | Asynchronous GitHub analysis completes successfully |
| `RESUME_ANALYSIS_COMPLETED` | PDF resume parsing completes successfully |
| `ADVISOR_REPORT_READY` | AI Career Report completes generation |
| `JOB_EXPIRING_SOON` | Saved job listing is closing in 3 days |

### UnreadCountResponse

```json
{ "count": 5 }
```

---

[◀ Previous (AI Advisor API Reference)](advisor.md) | [Next (Standard Taxonomy API Reference) ▶](taxonomy.md)

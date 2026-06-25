# Notification API Reference

Base URL: `/api/v1/notifications`

---

## Endpoints

| Method | Endpoint | Status | Auth | Description |
|--------|----------|--------|------|-------------|
| GET | `/` | 200 | USER | 알림 목록 (커서). Query: `cursor, size, unreadOnly` |
| PATCH | `/{notificationId}/read` | 200 | USER | 단건 읽음 처리 |
| PATCH | `/read-all` | 200 | USER | 전체 읽음 처리 |
| DELETE | `/{notificationId}` | 204 | USER | 알림 삭제 |
| GET | `/unread-count` | 200 | USER | 읽지 않은 알림 수 |

### NotificationItem

```json
{
  "notificationId": "notif-uuid",
  "type": "STRONG_MATCH_FOUND",
  "title": "강력 매칭 발견!",
  "body": "Backend Engineer @ Acme Corp 공고와 87% 매칭됩니다.",
  "read": false,
  "payload": { "matchId": "match-uuid", "jobId": "job-uuid" },
  "createdAt": "2026-06-25T12:00:00Z"
}
```

### Notification types

| type | 발생 조건 |
|------|---------|
| `STRONG_MATCH_FOUND` | 매칭 점수 85점 이상 |
| `GITHUB_SYNC_COMPLETED` | GitHub 동기화 완료 |
| `RESUME_ANALYSIS_COMPLETED` | 이력서 AI 분석 완료 |
| `ADVISOR_REPORT_READY` | AI 커리어 리포트 생성 완료 |
| `JOB_EXPIRING_SOON` | 관심 공고 마감 3일 전 |

### UnreadCountResponse

```json
{ "count": 5 }
```

---

> 알림은 이벤트 리스너가 도메인 이벤트를 구독하여 자동 생성됩니다.  
> Full flow: [wiki/backend/notification.md](../../../wiki/backend/notification.md)

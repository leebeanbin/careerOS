# 알림 API 명세서

🌐 [English](./notification.md) | **한국어**

기본 URL: `/api/v1/notifications`

---

## 엔드포인트 목록

| HTTP 메서드 | 엔드포인트 | 상태코드 | 인증 필요 | 설명 |
|--------|----------|--------|------|-------------|
| GET | `/` | 200 | USER | 수신된 알림 목록 조회 (커서). 쿼리: `cursor, size, unreadOnly` |
| PATCH | `/{notificationId}/read` | 200 | USER | 특정 단건 알림 읽음 처리 |
| PATCH | `/read-all` | 200 | USER | 전체 미읽음 알림 일괄 읽음 처리 |
| DELETE | `/{notificationId}` | 204 | USER | 알림 삭제 |
| GET | `/unread-count` | 200 | USER | 아직 읽지 않은 미독 알림 수 조회 |

### 알림 항목 데이터 예시 (NotificationItem)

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

### 알림 타입 종류 (Notification Types)

| 알림 타입 코드 | 시스템 내부 발생 조건 |
|------|---------|
| `STRONG_MATCH_FOUND` | 신규 매칭 적합도 연산 점수가 85점 이상일 때 |
| `GITHUB_SYNC_COMPLETED` | 백그라운드 GitHub 동기화 및 기여도 분석이 완료되었을 때 |
| `RESUME_ANALYSIS_COMPLETED` | 업로드한 이력서의 AI 텍스트 데이터 파싱이 완수되었을 때 |
| `ADVISOR_REPORT_READY` | AI 진단 보고서 생성이 끝나 즉시 조회가 가능할 때 |
| `JOB_EXPIRING_SOON` | 북마크에 저장한 채용 정보의 공고 마감일이 3일 남았을 때 |

### 미독 알림 수 응답 구조 (UnreadCountResponse)

```json
{ "count": 5 }
```

---

> 모든 알림(Notification)은 백엔드의 다양한 도메인 이벤트를 리스너가 비동기 구독하여 이벤트 발행 단계에서 실시간으로 자동 생성됩니다.

---

[◀ 이전 (어드바이저 API 레퍼런스)](advisor.ko.md) | [다음 (분류 체계 API 레퍼런스) ▶](taxonomy.ko.md)

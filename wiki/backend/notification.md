# Notification Domain

## 도메인 책임

도메인 이벤트를 구독하여 사용자에게 인앱 알림을 저장·조회·관리.  
현재 인앱(MongoDB) 전용. Push/Email 연동은 추후 단계.

> **2026-07 변경**: Discord dinobot 및 Telegram 외부 채널 연동이 완전 제거됨.  
> `DiscordWebhookChannel`, `TelegramNotificationChannel`, `NotificationChannelRouter`, `DiscordNotifyStep`이 삭제되었으며 채용 다이제스트/매치 알림은 이 인앱 알림 도메인을 통해 전달되어야 한다 (TODO #5 참조).

---

## API 표면

| Method | Endpoint | 응답코드 | 설명 |
|--------|----------|---------|------|
| GET | `/api/v1/notifications` | 200 | 알림 목록. Query: `cursor, size(default=20)`. 미읽음 우선 정렬 + 커서 페이지네이션 |
| PATCH | `/{notificationId}/read` | **204** | 단건 읽음 처리 (소유권 검증) |
| PATCH | `/read-all` | **204** | 전체 읽음 처리 |
| DELETE | `/{notificationId}` | **204** | 알림 삭제 (소유권 검증) |

---

## 알림 타입

| 타입 | 트리거 이벤트 | 설명 |
|------|------------|------|
| `STRONG_MATCH_FOUND` | StrongMatchFoundEvent | 강력 매칭 발견 |
| `RESUME_ANALYSIS_FAILED` | ResumeAnalysisFailedEvent | 이력서 분석 실패 |
| `GITHUB_SYNC_FAILED` | GithubSyncFailedEvent | GitHub 동기화 실패 |
| `WEEKLY_REPORT_READY` | AdvisorReportGeneratedEvent | 주간 어드바이저 리포트 생성 |
| `NEW_APPLY_NOW_RECOMMENDATION` | AdvisorReportGeneratedEvent | 즉시 지원 추천 포함 리포트 |
| `ADVISOR_REPORT_READY` | AdvisorReportGeneratedEvent | 어드바이저 리포트 준비 (동의어) |

---

## 핵심 플로우

### 생성 플로우

```
도메인 이벤트 (예: StrongMatchFoundEvent)
  → NotificationEventListener (@TransactionalEventListener AFTER_COMMIT)
    try-catch ALL → 이벤트 리스너 예외는 상위 전파하지 않음
    → NotificationService.createNotification(userId, type, message, metadata)
      → Notification.of(userId, type, message, metadata)  [read=false]
      → notificationRepository.save()
      → publishEvent(NotificationCreatedEvent)  [향후 Push 연동 확장 포인트]
```

### 조회 플로우

```
GET /api/v1/notifications?cursor=&size=20
  → notificationRepository.findByUserIdUnreadFirst(userId, cursor, fetchSize=min(size+1, 51))
  → hasNext = results.size() > size
  → nextCursor = last item의 id (hasNext인 경우)
  → 응답: {notifications[], nextCursor, hasNext}

※ 미읽음 우선 정렬: read=false 항목이 앞에 옴 (MongoDB sort 기준)
※ fetchSize 최대 51로 클램프 → size=50 요청이 최대
```

### 읽음 처리 / 삭제

```
PATCH /{notificationId}/read
  → getByIdOrThrow + assertOwnership(userId)
  → notification.markRead()
  → save()
  → 204 No Content

PATCH /read-all
  → notificationRepository.markAllReadByUserId(userId)  [MongoDB bulk update]
  → 204 No Content

DELETE /{notificationId}
  → getByIdOrThrow + assertOwnership(userId)
  → notificationRepository.deleteById(notificationId)  [하드 삭제]
  → 204 No Content
```

---

## 운영 주의사항

### A. 동시성 / 분산 환경

| 시나리오 | 위험도 | 현황 |
|----------|--------|------|
| 동시 createNotification (동일 이벤트 중복 발행) | 낮음 | 중복 알림 저장 가능. 이벤트 멱등성 없음 ⚠️ |
| markAllRead 동시 요청 | 낮음 | MongoDB bulk update 원자적 — 문제 없음 ✅ |

### B. DB / 쿼리 성능

| 쿼리 | 인덱스 | 비고 |
|------|--------|------|
| `findByUserIdUnreadFirst` | `notifications.userId @Indexed` ✅ | read=false 복합 인덱스 없음 ⚠️ |
| `markAllReadByUserId` | userId index 활용 | bulk update — 개수 많을 시 lock 시간 주의 |
| `deleteById` | `_id` PK ✅ | 빠름 |

**권장**: `{userId: 1, read: 1, _id: -1}` 복합 인덱스 추가 → 미읽음 우선 정렬 쿼리 최적화.

### C. 외부 의존성 장애 격리

- 현재 외부 의존성 없음 (인앱 저장 전용) ✅
- `NotificationCreatedEvent` → 향후 Push 알림 연동 시 외부 API 격리 필요

### D. 큐 / 비동기 처리

- **이벤트 리스너**: `@TransactionalEventListener(AFTER_COMMIT)` — 트랜잭션 커밋 후 실행.
  리스너 내 예외는 catch + log, 상위 전파 없음. → 알림 저장 실패 감지 수단 없음.
- **fetchSize 클램프**: `Math.min(size+1, 51)` → 최대 50개 한 번에 반환. unbounded 조회 방지 ✅.

### E. 메모리 / 스레드

- 쿼리 결과 최대 51개 로드 — 안전 ✅
- 단건 삭제(하드 삭제) — 서비스 규모 고려 시 소프트 삭제(deleted=true) 전환 고려

### F. 보안 / 데이터 무결성

| 항목 | 상태 |
|------|------|
| 단건 소유권 검증 | `notification.assertOwnership(userId)` — markRead, delete 경로 ✅ |
| markAllRead 소유권 | userId 파라미터로 필터링 → 본인 알림만 처리 ✅ |
| metadata 민감 데이터 | jobId, reportId 등 ID 값만 저장 — PII 없음 ✅ |
| 이벤트 리스너 예외 억제 | 알림 저장 실패 시 사용자 통보 없음. 중요 알림 유실 가능 ⚠️ |

---

## 테스트 커버리지 매트릭스

| 테스트 클래스 | 유형 | 커버 시나리오 |
|--------------|------|--------------|
| `NotificationControllerTest` | WebMvcTest | list 200, list cursor/size 200, list 빈결과 200, markRead 204, markRead 없음 404, markAllRead 204, delete 204, delete 없음 404 |
| `NotificationServiceTest` | Unit | createNotification, list cursor pagination, markRead 성공, markRead 타인 403, markAllRead, delete |
| `NotificationEventListenerTest` | Unit | 각 이벤트 타입 → createNotification 호출 검증, 예외 억제 검증 |

### 커버리지 갭

| 누락 시나리오 | 우선순위 |
|--------------|---------|
| MongoNotificationRepository 통합 테스트 | 중 |
| list 미읽음 우선 정렬 순서 검증 | 중 |
| fetchSize 클램프 (size=50+) 경계 테스트 | 낮음 |

---

## 알려진 제약 및 TODO

| # | 제약 | 영향 | 권장 조치 |
|---|------|------|-----------|
| 1 | `{userId, read, _id DESC}` 복합 인덱스 없음 | 미읽음 우선 정렬 쿼리 풀스캔 | Flyway/MongoDB init: `{userId:1, read:1, _id:-1}` |
| 2 | 이벤트 중복 발행 시 중복 알림 저장 | UX 노이즈 | 이벤트 idempotencyKey 기반 dedup 또는 upsert |
| 3 | 알림 저장 실패 감지 수단 없음 | 중요 이벤트 유실 | 메트릭 카운터(Micrometer) + 알림 저장 실패율 모니터링 |
| 4 | 하드 삭제 | 감사 추적 불가 | 소프트 삭제(deleted=true) + TTL 정책 고려 |
| 5 | Push/Email 연동 없음 | 앱 미실행 시 알림 수신 불가 | FCM/APNs 연동 또는 이메일 다이제스트 (향후) |

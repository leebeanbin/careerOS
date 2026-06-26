# 구조화된 로그 필드

🌐 [English](./logging-fields.md) | **한국어**

CareerOS는 Logback + JSON 인코더를 사용해 구조화 로그를 출력합니다. 모든 로그는 CloudWatch Logs → Grafana Loki로 전송됩니다.

---

## 공통 필드

모든 로그에 포함되는 MDC 필드:

| 필드 | 타입 | 설명 | 예시 |
|------|------|------|------|
| `traceId` | string | 요청 추적 ID (UUID) | `"a1b2c3d4-..."` |
| `userId` | number | 인증된 사용자 ID (미인증 시 null) | `42` |
| `level` | string | 로그 레벨 | `"INFO"` |
| `logger` | string | 로거 클래스명 | `"com.careeros.domain.match.service.MatchServiceImpl"` |
| `thread` | string | 스레드명 | `"eventExecutor-1"` |
| `timestamp` | ISO-8601 | 로그 발생 시각 | `"2026-06-25T12:00:00.123Z"` |

---

## traceId 전파 경로

```
HTTP 요청
  └── JwtAuthenticationFilter → MDC.put("traceId", UUID)
        └── @TransactionalEventListener (eventExecutor 스레드)
              └── Redis Queue Worker (scheduledExecutor 스레드)
```

`@Async` 실행 시 MDC는 TaskDecorator를 통해 전파됩니다.

---

## 도메인별 주요 로그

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

## CloudWatch Logs Insights 쿼리 예시

```
# 특정 사용자의 매칭 실패
fields @timestamp, message, exception
| filter userId = 42 and message like "Match calculation failed"
| sort @timestamp desc
| limit 20

# 최근 5xx 에러 traceId 추출
fields @timestamp, traceId, message
| filter level = "ERROR"
| sort @timestamp desc
| limit 50
```

---

[◀ 이전](../deployment/docker-compose.ko.md) | [메인 인덱스](../../README.ko.md) | [다음 ▶](grafana.ko.md)

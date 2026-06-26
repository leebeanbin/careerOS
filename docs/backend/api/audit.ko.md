# 감사 로그 API 명세서

🌐 [English](./audit.md) | **한국어**

기본 URL: `/api/v1/audit`

---

## AI 호출 이력 (AI Call History)

| HTTP 메서드 | 엔드포인트 | 상태코드 | 인증 필요 | 설명 |
|--------|----------|--------|------|-------------|
| GET | `/ai-calls` | 200 | ADMIN | 시스템 AI 호출 이력 목록 조회 (커서). 쿼리: `userId, provider, status, cursor, size` |
| GET | `/ai-calls/{callId}` | 200 | ADMIN | 특정 단건 AI 호출 세부 내역 조회 |

### AI 호출 항목 데이터 예시 (AiCallHistoryItem)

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

## 도메인 감사 이벤트 로그 (Domain Event Log)

| HTTP 메서드 | 엔드포인트 | 상태코드 | 인증 필요 | 설명 |
|--------|----------|--------|------|-------------|
| GET | `/events` | 200 | ADMIN | 시스템 도메인 이벤트 감사 로그 조회. 쿼리: `userId, eventType, from, to, cursor, size` |

### 이벤트 로그 데이터 예시 (AuditEventItem)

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

### 추적 관리 대상 도메인 이벤트

| 이벤트 식별자 (eventType) | 기록 시점 | 실패 관련 기록 여부 |
|-----------|---------|---------|
| `GITHUB_SYNCED` | AFTER_COMMIT (트랜잭션 커밋 완료 후) | — |
| `JOB_NORMALIZED` | AFTER_COMMIT (트랜잭션 커밋 완료 후) | — |
| `MATCH_CALCULATED` | AFTER_COMMIT (트랜잭션 커밋 완료 후) | — |
| `RESUME_ANALYSIS_FAILED` | AFTER_ROLLBACK (트랜잭션 롤백 완료 후) | 기록함 (✓) |

- 정상 흐름 이벤트는 비즈니스 트랜잭션이 온전히 디스크에 커밋된 직후(`AFTER_COMMIT`)에 발송 및 기록됩니다.
- 이력서 분석 실패와 같은 예외적 오류 감지 이벤트(`AFTER_ROLLBACK`)는 메인 트랜잭션이 롤백 처리된 후, 시스템 감사를 위해 독자적인 트랜잭션 생명주기를 빌려 분리 기록됩니다.

---

[◀ 이전 (분류 체계 API 레퍼런스)](taxonomy.ko.md) | [다음 (프론트엔드 인덱스 명세) ▶](../../frontend/README.ko.md)

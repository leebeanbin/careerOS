# ADR-005: Spring ApplicationEvent 기반 도메인 간 결합 해소

🌐 [English](./ADR-005-spring-application-event.md) | **한국어**

* **Status:** Accepted
* **Date:** 2025-11
* **Author(s):** leebeanbin

---

## Context & Problem Statement

CareerOS는 14개 도메인이 한 애플리케이션 안에 공존한다. 이력서 업로드(resume) → AI 분석 큐잉 → 후보자 그래프 갱신(candidate) → 매칭 재계산(match)처럼 연쇄 작업이 도메인 경계를 넘어 발생한다.

도메인 서비스가 다른 도메인 서비스를 직접 주입·호출하면:
- 순환 의존이 발생하기 쉽고
- 핵심 트랜잭션이 불필요하게 길어지며 (커넥션 점유)
- 하나의 서비스 변경이 연쇄 도메인에 컴파일 에러를 유발한다

---

## Decision Drivers

* 도메인 간 직접 의존 금지 (단방향 의존 방향 유지)
* 트랜잭션 커밋 후 비동기 큐잉 — HTTP 응답 지연 최소화
* 14개 도메인 전반에 일관된 이벤트 패턴 적용
* 이벤트 손실 없이 at-least-once 보장 (Redis 큐와 연동)

---

## Considered Options

1. **도메인 서비스 직접 주입** — ServiceA → ServiceB.method()
2. **Kafka/RabbitMQ 외부 메시지 브로커** — 메시지로 도메인 분리
3. **Spring ApplicationEvent + @TransactionalEventListener** ← 선택

---

## Decision Outcome

Chosen Option: **Option 3**.

각 도메인은 자신의 이벤트(`XxxEvent`)만 발행하고, 수신은 `XxxEventListener`가 담당한다. 리스너는 트랜잭션 커밋 **이후**에 비동기로 Redis 큐에 메시지를 넣는다.

**패턴 구조:**
```
domain/{domain}/event/
  XxxEvent           ← record 타입 (traceId, userId, entityId)
  XxxEventListener   ← @TransactionalEventListener + @Async
```

**실제 구현 (ResumeEventListener):**
```java
@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
@Async("eventExecutor")
public void onResumeUploaded(ResumeUploadedEvent event) {
    redisQueueConsumer.enqueue(queueKey,
        objectMapper.writeValueAsString(new ResumeAnalysisMessage(
            event.traceId(), event.userId(), event.resumeId())));
}
```

**5개 이벤트 리스너:**

| 도메인 | 리스너 | 발행 주체 |
|--------|--------|---------|
| resume | ResumeEventListener | ResumeServiceImpl |
| github | GithubEventListener | GithubServiceImpl |
| job | JobEmbeddingEventListener | JobNormalizationServiceImpl |
| candidate | CandidateEventListener | ResumeAnalysisServiceImpl, GithubAnalysisServiceImpl |
| audit | AuditEventListener | 전 도메인 |

**`TransactionPhase.AFTER_COMMIT` 선택 이유:**
- BEFORE_COMMIT 시 이벤트 처리 실패가 원 트랜잭션 롤백을 유발 (원하지 않는 동작)
- AFTER_ROLLBACK 처리 불필요 — 롤백된 엔티티로 큐잉하지 않음

> [!IMPORTANT]
> **트랜잭션 페이즈 설계 (AFTER_COMMIT)**: `TransactionPhase.AFTER_COMMIT`을 지정하여 주 비즈니스 로직(DB 저장 등)이 데이터베이스에 완전히 커밋된 후에만 후행 비동기 이벤트가 실행되도록 제어합니다. 만약 데이터가 정상 커밋되지 않고 롤백되었을 경우, 비동기 분석 큐가 도는 불필요한 현상을 차단합니다.

**traceId 전파:** `XxxEvent`가 MDC traceId를 필드로 포함 → 큐 메시지에 직렬화 → Worker 복원.

### Consequences

* **Positive:**
  - 도메인 서비스 간 직접 의존 없음 — 14개 도메인이 이벤트로만 통신
  - 원 트랜잭션 커밋 후 비동기 큐잉 → HTTP 응답에 영향 없음
  - Redis 큐와 조합 시 at-least-once 보장 (ADR-003 참조)
  - traceId로 HTTP 요청부터 Worker 처리까지 로그 추적 가능
* **Negative/Trade-offs:**
  - 이벤트 직렬화 실패 시 log.error만 남고 메시지 유실 (재시도 없음)
  - @Async 예외가 상위로 전파되지 않아 별도 모니터링 필요
  - 이벤트 흐름이 코드 탐색으로 보이지 않음 (IDE 이동 어려움)

> [!WARNING]
> **@Async 사용 시 트랜잭션 전파 유의**: `@Async` 어노테이션이 붙은 비동기 메서드는 기존 트랜잭션과 독립된 새로운 스레드에서 돌기 때문에 기존 트랜잭션 컨텍스트를 공유하지 못합니다. 따라서 리스너 단에서 DB 쓰기나 읽기 작업을 트랜잭션 하에서 다시 돌리려면 `@Transactional` 등을 명시해주어야 합니다.

---

## Options Comparison Matrix

| Criteria | 직접 주입 | 외부 브로커 | Spring ApplicationEvent |
|---|---|---|---|
| **도메인 결합 해소** | ❌ | ✅ | ✅ |
| **트랜잭션 격리** | ❌ 같은 TX | ✅ | ✅ AFTER_COMMIT |
| **추가 인프라** | ❌ 없음 | ✅ 필요 | ❌ 없음 |
| **at-least-once** | — | ✅ | ✅ (Redis 큐 연동) |
| **구현 복잡도** | 낮음 | 높음 | 낮음 |

---

[◀ 이전](ADR-004-ai-provider-abstraction.ko.md) | [메인 인덱스](../../README.ko.md) | [다음 ▶](ADR-006-modular-monolith.ko.md)

# ADR-003: Redis Queue + @Scheduled Worker 기반 비동기 처리

🌐 [English](./ADR-003-redis-queue-worker.md) | **한국어**

* **Status:** Accepted
* **Date:** 2025-11
* **Author(s):** leebeanbin

---

## Context & Problem Statement

이력서 AI 분석, GitHub 동기화, 공고 AI 정규화, 매칭 점수 재계산, 어드바이저 리포트 생성은 모두 수 초~수 분이 소요되는 작업이다. API 요청 스레드를 블로킹하지 않고, 메시지 손실 없이 비동기로 처리해야 한다.

> [!NOTE]
> 동기(Blocking) 처리는 모바일이나 봇 클라이언트의 HTTP 연결 타임아웃을 유발할 뿐만 아니라 스레드 풀 고갈 현상을 일으킵니다. 비동기 큐잉을 통해 백그라운드 워커가 작업을 독립적으로 처리하도록 설계하는 것이 생명주기 제어에 필수적입니다.

5개의 독립적인 비동기 파이프라인을 일관된 방식으로 구현해야 한다.

---

## Decision Drivers

* API 응답 지연 없이 비동기 처리 필요
* Redis가 이미 캐시·락 목적으로 인프라에 포함 — 추가 인프라 도입 비용 최소화
* MVP 단계 — Kafka 클러스터 운영 오버헤드 회피
* 처리 중 인스턴스 재시작 시 메시지 손실 방지 필요 (at-least-once)
* Worker별 독립 소비 속도 조절 필요 (각 작업의 처리 시간 상이)

---

## Considered Options

1. **Spring @Async + 메모리 큐** — ThreadPoolTaskExecutor 기반
2. **Kafka** — 분산 메시지 스트리밍
3. **RabbitMQ** — AMQP 메시지 브로커
4. **Redis RPOPLPUSH + @Scheduled Worker** ← 선택

---

## Decision Outcome

Chosen Option: **Option 4**.

각 비동기 작업마다 Redis List 큐 하나 + @Scheduled Worker 하나를 쌍으로 구성한다.

```
이벤트 리스너 (AFTER_COMMIT)
  → LPUSH queue:{domain} {payload, traceId, userId}

@Scheduled Worker (fixedDelay)
  → RPOPLPUSH queue:{domain} queue:{domain}:inflight  ← at-least-once 보장
  → 처리 성공: LREM :inflight (ack)
  → 처리 실패: LREM :inflight + LPUSH queue:{domain}:dlq (nack)
```

**실제 구현 (`RedisQueueConsumer`):**
- `poll()`: `RPOPLPUSH` — 메시지를 inflight 리스트로 원자 이동 후 반환
- `ack()`: inflight 리스트에서 메시지 제거
- `nack()`: inflight 제거 + DLQ(`queue:{domain}:dlq`)에 추가

> [!IMPORTANT]
> **인플라이트(In-flight) 메시지 고착 감지**: 소비 도중 서버 비정상 다운 발생 시, 메시지가 `inflight` 리스트에 머물러 있는 상태(고착)가 발생할 수 있습니다. 큐 대기 시간 모니터링 경보를 구성하고, 필요 시 고착된 메시지를 수동으로 재할당하기 위한 장애 처리 런북([GitHub 동기화 고착 해결](../playbooks/github-sync-stuck.ko.md))을 준수해야 합니다.

**5개 파이프라인:**

| Worker | 큐 | fixedDelay |
|--------|-----|-----------|
| ResumeAnalysisWorker | queue:resume-analysis | 1000ms |
| GithubSyncWorker | queue:github-sync | 1000ms |
| JobNormalizationWorker | queue:job-normalization | 500ms |
| MatchRecalculationWorker | queue:match-recalculation | 2000ms |
| AdvisorReportWorker | queue:advisor-report | - |

**MDC traceId 전파:** 이벤트 리스너 → 큐 메시지에 직렬화 → Worker 복원 → 로그에서 HTTP 요청 추적 가능.

### Consequences

* **Positive:**
  - Redis 단일 인프라로 캐시 + 큐 + 락 모두 처리
  - `RPOPLPUSH` 기반 at-least-once 보장 (처리 중 재시작 → inflight 메시지 재처리 가능)
  - `nack` 시 DLQ 이동 → 영구 실패 메시지 분리 보관
  - Worker마다 fixedDelay 독립 조정 가능
* **Negative/Trade-offs:**
  - Kafka 대비 파티셔닝/컨슈머 그룹 없음 → Worker 수평 확장 어려움
  - 다중 인스턴스 환경에서 Worker 중복 실행 가능 (멱등성 설계 필요)
  - inflight 메시지 모니터링 별도 구현 필요
  - 트래픽 급증 시 Kafka 전환 고려 (큐 키 이름만 변경하면 하위 호환)

---

## Options Comparison Matrix

| Criteria | @Async 메모리 | Kafka | RabbitMQ | Redis Queue |
|---|---|---|---|---|
| **추가 인프라** | ❌ 없음 | ✅ 클러스터 필요 | ✅ 브로커 필요 | ❌ 기존 Redis |
| **at-least-once** | ❌ | ✅ | ✅ | ✅ (RPOPLPUSH) |
| **DLQ** | ❌ | ✅ | ✅ | ✅ (:dlq suffix) |
| **수평 확장** | 어려움 | ✅ 파티션 | ✅ | 제한적 |
| **운영 복잡도** | 낮음 | 높음 | 중간 | 낮음 |
| **MVP 적합성** | ⚠️ 재시작 손실 | ⚠️ 과도 | 중간 | ✅ |

---

[◀ 이전](ADR-002-jwt-redis-token.ko.md) | [메인 인덱스](../../README.ko.md) | [다음 ▶](ADR-004-ai-provider-abstraction.ko.md)

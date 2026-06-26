# DL-002: 도메인 이벤트 리스너 트랜잭션 페이즈 선택

🌐 [English](./DL-002-event-listener-phase.md) | **한국어**

* **날짜:** 2026-06  
* **상태:** 확정

---

## 결정

Spring 도메인 이벤트 리스너를 `@EventListener` 대신 `@TransactionalEventListener`로 통일하고, 페이즈를 아래 규칙으로 선택한다:

- **성공 후속 작업** (캐시 무효화, 큐 enqueue, 감사 로그) → `AFTER_COMMIT`
- **실패 감사 기록** (분석 실패, 동기화 오류) → `AFTER_ROLLBACK`

---

## 배경

`@EventListener`는 **트랜잭션 내에서 즉시 실행**된다. 이로 인해:

1. 이벤트 핸들러가 실행된 후 트랜잭션이 롤백되면 **부작용(캐시 무효화, 큐 enqueue)이 이미 적용**된 상태가 됨
2. Redis 캐시 무효화 후 롤백 → 캐시는 비워졌지만 DB에는 변경사항 없음 (정합성 깨짐)
3. 큐 enqueue 후 롤백 → Worker가 존재하지 않는 데이터를 처리하려 시도

`AFTER_COMMIT`을 사용하면 트랜잭션이 성공적으로 커밋된 후에만 이벤트 핸들러가 실행된다.

---

## AFTER_ROLLBACK 사용 이유

`ResumeAnalysisFailedEvent`는 분석 트랜잭션이 **롤백된 후** 감사 기록을 남겨야 한다.  
`AFTER_COMMIT`을 쓰면 롤백 시 이벤트 핸들러 자체가 실행되지 않아 실패 기록이 누락된다.

---

## 수정 범위

- `domain/audit/event/AuditEventListener.java`
- `domain/candidate/event/CandidateEventListener.java`
- `domain/job/event/JobEventListener.java`
- `domain/match/event/MatchEventListener.java`

---

[◀ 이전](DL-001-cursor-pagination.ko.md) | [메인 인덱스](../../README.ko.md) | [다음 ▶](../playbooks/high-error-rate.ko.md)

# ADR-001: PostgreSQL + MongoDB 혼용 전략

🌐 [English](./ADR-001-postgresql-mongodb-hybrid.md) | **한국어**

* **Status:** Accepted
* **Date:** 2025-11
* **Author(s):** leebeanbin

---

## Context & Problem Statement

CareerOS는 다음 두 가지 성격이 다른 데이터를 저장해야 한다:

1. **사용자 계정 데이터** — 이메일 유니크 제약, 트랜잭션 보장이 필요한 정형 데이터.
2. **커리어 도메인 데이터** — AI 분석 결과(중첩 문서), 1536차원 임베딩 벡터, 소스별로 스키마가 다른 채용 공고 등 비정형·유연 스키마 데이터.

단일 DB 선택 시 어느 쪽이든 트레이드오프가 생긴다.

> [!NOTE]
> 단일 데이터베이스(RDB만 혹은 NoSQL만)를 강제할 경우, 유니크 제약 및 관계형 트랜잭션이 요구되는 인증 시스템과 계층형 임베딩/유연한 스키마가 필요한 AI 도메인이 서로 충돌하게 됩니다.

---

## Decision Drivers

* 이메일 유니크 제약 + 비밀번호 인증 — RDBMS의 트랜잭션 보장이 필요
* AI 분석 결과, 임베딩 벡터 — MongoDB의 유연 스키마와 Atlas Vector Search 필요
* 채용 공고 원문(`rawPayload`)과 정규화 결과 — 스키마가 소스마다 상이
* 개발 속도 — JPA(PostgreSQL) 로 User 계정 관리, MongoRepository 로 나머지 처리

---

## Considered Options

1. **PostgreSQL 단독** — 모든 데이터를 RDB로 관리
2. **MongoDB 단독** — 모든 데이터를 Document DB로 관리
3. **PostgreSQL(User) + MongoDB(나머지)** ← 선택

---

## Decision Outcome

Chosen Option: **Option 3 (혼용)**.

`users` 테이블만 PostgreSQL에 두고 JPA + Flyway 로 관리한다.  
나머지 21개 컬렉션(채용 공고, 이력서, 매칭, 그래프 등)은 모두 MongoDB에 저장한다.

도메인 간 참조는 `userId(Long, PostgreSQL PK)` 와 `jobId(String, MongoDB ObjectId)` 로만 연결한다.

> [!IMPORTANT]
> **애플리케이션 레벨 데이터 정합성**: 두 DB 간에 물리적인 Foreign Key 제약 조건이 존재하지 않습니다. 이에 따라 영속성 쓰기/삭제 시 연쇄 삭제(Cascade Delete) 등 데이터 무결성은 백엔드 애플리케이션 레벨에서 이벤트나 트랜잭션 수단을 통해 직접 보장해야 합니다.

### Consequences

* **Positive:**
  - User 인증·권한은 RDB 트랜잭션 + Unique 제약으로 안전하게 처리
  - AI 분석 결과 (ResumeAnalysisResult), 임베딩 벡터 (List\<Double\> 1536차원) 를 MongoDB에 자연스럽게 저장
  - MongoDB Atlas Vector Search로 시맨틱 유사 공고 검색 가능
  - 각 소스(Greenhouse, Lever 등)마다 스키마가 다른 raw payload 저장에 유리
* **Negative/Trade-offs:**
  - 두 DB 관리 필요 (운영 복잡도 증가)
  - User와 도메인 데이터 간 Join 불가 → 애플리케이션에서 `userId` 로 조회
  - MongoDB 트랜잭션 미사용 (단순 단건 저장 위주 — 서비스 레벨에서 이벤트 패턴으로 보완)

---

## Options Comparison Matrix

| Criteria | PostgreSQL 단독 | MongoDB 단독 | PostgreSQL + MongoDB |
|---|---|---|---|
| **트랜잭션 보장** | ✅ 완전 지원 | ⚠️ 제한적 | ✅ User 영역 완전 지원 |
| **벡터 검색** | ❌ pgvector 필요 | ✅ Atlas Vector Search | ✅ MongoDB 활용 |
| **유연 스키마** | ❌ 마이그레이션 필요 | ✅ 자유로움 | ✅ MongoDB 영역 자유로움 |
| **운영 복잡도** | 낮음 | 낮음 | 높음 (DB 2개) |
| **임베딩 저장** | ⚠️ ARRAY 타입 | ✅ 네이티브 배열 | ✅ |

---

[◀ 이전](../backend/database/erd.ko.md) | [메인 인덱스](../../README.ko.md) | [다음 ▶](ADR-002-jwt-redis-token.ko.md)

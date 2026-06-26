# ADR-002: JWT + Redis 이중 토큰 관리

🌐 [English](./ADR-002-jwt-redis-token.md) | **한국어**

* **Status:** Accepted
* **Date:** 2025-11
* **Author(s):** leebeanbin

---

## Context & Problem Statement

API 서버는 무상태(stateless)를 유지하면서도 다음 두 요구사항을 동시에 충족해야 한다:

1. **즉시 토큰 무효화** — 로그아웃, 계정 탈퇴 시 기존 accessToken을 즉시 사용 불가하게 만들어야 한다.
2. **refreshToken 탈취 방지** — refreshToken 재사용(Replay Attack) 감지 및 Rotation.

순수 JWT(서명 검증만)는 만료 전 무효화가 불가능하다.

> [!NOTE]
> 일단 클라이언트에 발급된 JWT는 유효 기간이 만료되기 전까지 서버가 직접 무효화할 수 없습니다. 따라서 즉각적인 차단(탈퇴, 강제 로그아웃 등)을 구현하기 위해서는 서버 측 상태 관리가 반드시 병행되어야 합니다.

---

## Decision Drivers

* Spring Security Stateless 구성 (세션 없음)
* refreshToken 탈취 감지 — 동일 토큰으로 두 번 reissue 시도 → 401
* 로그아웃/탈퇴 즉시 차단 필요
* Redis는 이미 큐·캐시·분산 락 목적으로 인프라에 포함 — 추가 의존성 없음

---

## Considered Options

1. **순수 JWT (서명 검증만)** — Redis 없이 토큰 자체 검증
2. **세션 기반 인증** — Spring Security 세션 + DB/Redis 세션 저장
3. **JWT + Redis Denylist** — 무효화된 토큰 ID를 Redis에 저장
4. **JWT + Redis 전체 저장 (Rotation)** ← 선택

---

## Decision Outcome

Chosen Option: **Option 4**.

accessToken(JWT)과 refreshToken(UUID) 모두 Redis에 저장한다.

```
accessToken:  JWT (1h TTL)   → Redis key: access:{userId}
refreshToken: UUID (7d TTL)  → Redis key: refresh:{token} = userId
```

**토큰 순환 (Rotation):**
- reissue 요청 시 기존 refreshToken 삭제 + 신규 발급 (원자적 교체)
- 로그아웃 시 `deleteAll(userId)` — access + refresh 동시 삭제

**검증 순서:**
1. JWT 서명 + 만료 검증
2. Redis `access:{userId}` 존재 여부 검증 → 없으면 401 (로그아웃된 토큰)

> [!IMPORTANT]
> **Redis 조회 부하 및 장애 전파**: 모든 API 호출에 대해 Redis 1회 조회가 수반됩니다. Redis 클러스터 장애 시 전체 시스템의 인증 기능이 정지(SPOF)될 수 있으므로, Redis 고가용성(HA) 구성(Sentinel 혹은 Cluster)이 필수로 요구됩니다.

### Consequences

* **Positive:**
  - 로그아웃 즉시 토큰 무효화 (Redis TTL 기반)
  - refreshToken Rotation → 탈취된 구 토큰 재사용 불가
  - Redis 이미 인프라에 존재 → 추가 운영 비용 없음
* **Negative/Trade-offs:**
  - Redis 장애 시 인증 전체 불가 → Redis HA(Sentinel/Cluster) 필요
  - reissue의 deleteRefreshToken + saveRefreshToken 두 명령 비원자적 (Lua 스크립트 원자화 가능)
  - 모든 API 요청이 Redis 조회 1회 추가 (accessToken 존재 검증)

---

## Options Comparison Matrix

| Criteria | 순수 JWT | 세션 기반 | JWT + Denylist | JWT + Redis 전체 저장 |
|---|---|---|---|---|
| **즉시 무효화** | ❌ | ✅ | ✅ | ✅ |
| **무상태** | ✅ | ❌ | ✅ | ✅ (Redis hit 있음) |
| **Replay 방지** | ❌ | ✅ | ❌ | ✅ (Rotation) |
| **Redis 의존** | ❌ | — | ✅ | ✅ |
| **구현 복잡도** | 낮음 | 낮음 | 중간 | 중간 |

---

[◀ 이전](ADR-001-postgresql-mongodb-hybrid.ko.md) | [메인 인덱스](../../README.ko.md) | [다음 ▶](ADR-003-redis-queue-worker.ko.md)

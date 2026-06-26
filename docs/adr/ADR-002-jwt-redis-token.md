# ADR-002: JWT + Redis Dual Token Management

🌐 **English** | [한국어](./ADR-002-jwt-redis-token.ko.md)

* **Status:** Accepted
* **Date:** 2025-11
* **Author(s):** leebeanbin

---

## Context & Problem Statement

The API server must remain stateless while simultaneously meeting the following two requirements:

1. **Immediate Token Invalidation** — Upon logout or account deletion, the existing `accessToken` must be rendered invalid immediately.
2. **Prevention of refreshToken Theft** — Detection of refreshToken reuse (Replay Attack) and Rotation.

Pure JWT (relying solely on signature verification) cannot be invalidated before expiration.

---

## Decision Drivers

* Spring Security Stateless configuration (no session).
* Detection of refreshToken theft — Attempting two reissues with the same token → 401.
* Immediate blocking required upon logout/account deletion.
* Redis is already included in the infrastructure for queueing, caching, and distributed locking — no additional dependencies required.

---

## Considered Options

1. **Pure JWT (Signature Validation Only)** — Verify tokens without Redis.
2. **Session-based Authentication** — Spring Security session + DB/Redis session store.
3. **JWT + Redis Denylist** — Store invalidated token IDs in Redis.
4. **JWT + Redis Full Storage (Rotation)** ← Selected

---

## Decision Outcome

Chosen Option: **Option 4**.

Both accessToken (JWT) and refreshToken (UUID) are stored in Redis.

```
accessToken:  JWT (1h TTL)   → Redis key: access:{userId}
refreshToken: UUID (7d TTL)  → Redis key: refresh:{token} = userId
```

**Token Rotation:**
- On reissue requests, delete the old refreshToken and issue a new one (atomic swap).
- On logout, perform `deleteAll(userId)` — deleting both access and refresh tokens.

**Validation Sequence:**
1. Verify JWT signature + expiration.
2. Verify existence in Redis `access:{userId}` -> if missing, return 401 (logged-out token).

### Consequences

* **Positive:**
  - Immediate token invalidation (based on Redis TTL).
  - refreshToken Rotation -> stolen/old tokens cannot be reused.
  - Redis is already in the infrastructure -> no extra operational cost.
* **Negative/Trade-offs:**
  - Authentication is unavailable if Redis fails -> Redis HA (Sentinel/Cluster) required.
  - Reissue operations (deleteRefreshToken + saveRefreshToken) are non-atomic (can be made atomic with Lua scripts).
  - Every API request incurs one Redis lookup (to verify accessToken existence).

---

## Options Comparison Matrix

| Criteria | Pure JWT | Session-based | JWT + Denylist | JWT + Redis Full Store |
|---|---|---|---|---|
| **Immediate Invalidation** | ❌ | ✅ | ✅ | ✅ |
| **Statelessness** | ✅ | ❌ | ✅ | ✅ (Redis hit) |
| **Replay Protection** | ❌ | ✅ | ❌ | ✅ (Rotation) |
| **Redis Dependency** | ❌ | — | ✅ | ✅ |
| **Implementation Complexity** | Low | Low | Medium | Medium |

---

[◀ Previous](ADR-001-postgresql-mongodb-hybrid.md) | [Main Index](../../README.md) | [Next ▶](ADR-003-redis-queue-worker.md)

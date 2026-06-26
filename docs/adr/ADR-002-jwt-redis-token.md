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

Pure JWT (relying solelyPure JWT (signature validation only) cannot be invalidated before expiration.

> [!NOTE]
> Once a JWT is issued to a client, it remains valid until its expiration time unless there is a mechanism to actively check its validity status server-side. For immediate revocation (e.g. logout or account deletion), server-side state tracking is required.

---

## Decision Drivers

* Spring Security Stateless configuration (no sessions).
* Prevent refreshToken theft — Reissue attempt with the same token twice → 401.
* Need for immediate block on logout/account deletion.
* Redis is already part of the infrastructure for queues, caching, and locks — no extra dependencies.

---

## Considered Options

1. **Pure JWT (signature validation only)** — Verify tokens independently without Redis.
2. **Session-based Authentication** — Spring Security Session + DB/Redis Session store.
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
- Reissue request: Delete existing refreshToken + issue new one (atomic swap).
- Logout request: `deleteAll(userId)` — deletes both access and refresh keys.

**Verification Order:**
1. Validate JWT signature + expiration.
2. Verify existence of Redis `access:{userId}` → If missing, return 401 (logged-out token).

> [!IMPORTANT]
> **Redis Query Overhead & SPOF Risk**: Every API request incurs a Redis look-up to verify the token status. A Redis cluster outage would freeze all authentication services. Setting up Redis High Availability (HA) using Sentinel or Clustering is highly recommended.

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

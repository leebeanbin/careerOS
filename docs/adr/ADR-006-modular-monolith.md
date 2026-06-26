# ADR-006: Modular Monolith (Single Spring Boot App instead of MSA)

🌐 **English** | [한국어](./ADR-006-modular-monolith.ko.md)

* **Status:** Accepted
* **Date:** 2025-11
* **Author(s):** leebeanbin

---

## Context & Problem Statement

CareerOS is a career platform with 14 closely coupled domains (auth, user, resume, github, job, match, advisor, candidate, digest, collector, taxonomy, notification, audit, agent+onboarding).

During early design stages, we needed to decide between microservices architecture (MSA) and a monolith.

---

## Decision Drivers

* MVP stage — minimize operational overhead.
* 14 domains are tightly coupled around users (`userId`) — high cost to separate service boundaries.
* Small team size — lack of resources/skills to manage distributed transactions and service meshes.
* Future MSA transition path — start with a monolith while maintaining clean domain boundaries.

---

## Considered Options

1. **Traditional Monolith** — Layered separation (globally shared controller / service / repository).
2. **Microservices (MSA)** — Domain-based independent services + API Gateway.
3. **Modular Monolith** ← Selected

---

## Decision Outcome

Chosen Option: **Option 3**.

We run a single Spring Boot application but strictly enforce package boundaries per domain.

**Package Structure:**
```
domain/
  auth/         controller, service, repository, entity, dto, event
  user/         controller, service, repository, entity, dto, event
  resume/       controller, service, repository, entity, dto, event
  github/       controller, service, repository, entity, dto, event
  job/          controller, service, repository, entity, dto, event, scheduler
  match/        controller, service, repository, entity, dto, event, scheduler
  advisor/      controller, service, repository, entity, dto, event, scheduler
  candidate/    service, repository, entity, event
  digest/       controller, service, step, scheduler
  collector/    controller, service, repository, entity, dto, scheduler
  taxonomy/     controller, service, repository, entity, dto
  notification/ controller, service, repository, entity, dto, event
  audit/        controller, service, repository, entity, event
  agent/        controller, service, step
  onboarding/   controller, service, step

global/
  ai/           AiClient, EmbeddingClient, BeanllmAiClient, harness/
  common/       RedisQueueConsumer, CursorEncoder, EnumUtils
  exception/    GlobalExceptionHandler
  security/     JwtAuthenticationFilter, SecurityConfig
  lock/         @DistributedLock, RedisLockAspect
  config/       AsyncConfig, RedisConfig, MongoConfig
  aop/          LoggingAspect
  storage/      S3StorageClient
```

**MSA Transition Readiness:**
- Communication between domains uses only Spring ApplicationEvents (direct service injection forbidden) — ADR-005.
- Each domain's `entity` does not import another domain's `entity` (referenced by `userId`/`jobId` String).
- Changing only the Redis queue key names allows workers to be moved to independent services.

> [!IMPORTANT]
> **Modular Decoupling Rule**: Direct injection of services belonging to other domains is strictly forbidden. Domain communication must occur solely through `ApplicationEvent` triggers. Entities must not declare JPA relationships (`@ManyToOne`, etc.) across domain boundaries; link them using raw IDs instead.

### Consequences

* **Positive:**
  - Single JVM — calls between domains are simple method calls (no network latency).
  - 1 Docker Compose, 1 Spring Boot app — simple operations.
  - Clear domain boundaries → minimizes the cost of future MSA decomposition.
  - Easy test isolation — load the entire context in a single ApplicationContext.
* **Negative/Trade-offs:**
  - No independent deployment per domain — full redeployment required.
  - Cannot scale out a specific domain independently under traffic spikes.
  - No compile-time enforcement of domain boundaries (package rules kept as a convention).

> [!TIP]
> **Enforcing Boundaries via Code**: Standardizing package structure conventions manually can be error-prone. It is recommended to implement ArchUnit tests to programmatically enforce domain boundary check rules during the build stage.

---

## Options Comparison Matrix

| Criteria | Traditional Monolith | MSA | Modular Monolith |
|---|---|---|---|
| **Operational Complexity** | Low | High | Low |
| **Domain Boundary** | ❌ None | ✅ Service Isolation | ✅ Package Isolation |
| **Independent Deployment** | ❌ | ✅ | ❌ |
| **MSA Readiness** | ❌ Difficult | — | ✅ Boundaries Kept |
| **MVP Suitability** | ⚠️ Tech Debt | ❌ Excessive | ✅ |

---

[◀ Previous](ADR-005-spring-application-event.md) | [Main Index](../../README.md) | [Next ▶](ADR-007-deterministic-match-scoring.md)

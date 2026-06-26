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

**MSA Transition Preparations:**
- Domain-to-domain communication relies solely on Spring ApplicationEvent (no direct service injection) — ADR-005.
- Each domain's `entity` does not import other domains' `entity` classes (references them using `userId` / `jobId` String).
- By changing only Redis queue key names, Workers can easily be relocated to independent services.

### Consequences

* **Positive:**
  - Single JVM — cross-domain calls are method calls (no network hop, low latency).
  - 1 Docker Compose, 1 Spring Boot — simple operation.
  - Clean domain boundaries → minimizes future MSA separation costs.
  - Easy test isolation — load the entire context in a single ApplicationContext.
* **Negative/Trade-offs:**
  - Independent deployment per domain is not possible — requires full redeployment.
  - Cannot scale out a specific domain independently when its traffic spikes.
  - Compile-time package boundary enforcement is not automatically enforced (relies on convention).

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

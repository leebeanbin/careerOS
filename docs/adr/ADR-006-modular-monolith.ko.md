# ADR-006: 모듈러 모놀리스 (MSA 대신 단일 Spring Boot 앱)

🌐 [English](./ADR-006-modular-monolith.md) | **한국어**

* **Status:** Accepted
* **Date:** 2025-11
* **Author(s):** leebeanbin

---

## Context & Problem Statement

CareerOS는 14개 도메인(auth, user, resume, github, job, match, advisor, candidate, digest, collector, taxonomy, notification, audit, agent+onboarding)이 긴밀하게 연결된 커리어 플랫폼이다.

초기 설계 시 마이크로서비스(MSA)와 모놀리스 중 어느 방향으로 갈지 결정이 필요했다.

---

## Decision Drivers

* MVP 단계 — 운영 오버헤드 최소화
* 14개 도메인이 사용자(userId) 중심으로 강하게 연결 — 서비스 경계 분리 비용 큼
* 팀 규모 소수 — 분산 트랜잭션·서비스 메시 관리 역량 부재
* 미래 MSA 전환 가능성 — 도메인 경계를 명확히 유지하면서 모놀리스 시작

---

## Considered Options

1. **전통적 모놀리스** — 레이어별 분리 (controller / service / repository 전역 공유)
2. **마이크로서비스 (MSA)** — 도메인별 독립 서비스 + API Gateway
3. **모듈러 모놀리스** ← 선택

---

## Decision Outcome

Chosen Option: **Option 3**.

단일 Spring Boot 애플리케이션이지만 도메인별 패키지 경계를 강제한다.

**패키지 구조:**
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

**MSA 전환 준비 장치:**
- 도메인 간 통신은 Spring ApplicationEvent만 사용 (직접 서비스 주입 금지) — ADR-005
- 각 도메인 `entity`는 다른 도메인 `entity`를 import하지 않음 (userId/jobId String 참조)
- Redis 큐 키 이름만 변경하면 Worker를 독립 서비스로 이전 가능

> [!IMPORTANT]
> **모듈러 결합 해제 원칙**: 도메인 간의 서비스 주입을 완전히 배제하고, 도메인 간 통신은 오직 `ApplicationEvent`를 통해서만 수행합니다. 엔티티 간에는 외래 키 참조나 연관관계 맵핑(`@OneToMany` 등)을 금지하고 ID(기본 타입 혹은 문자열)만으로 참조합니다.

### Consequences

* **Positive:**
  - 단일 JVM — 도메인 간 호출이 메서드 호출 (네트워크 없음, 레이턴시 낮음)
  - Docker Compose 1개, Spring Boot 1개 — 운영 단순
  - 도메인 경계 명확 → 미래 MSA 분리 비용 최소화
  - 테스트 격리 용이 — 전체 컨텍스트를 단일 ApplicationContext로 로드
* **Negative/Trade-offs:**
  - 도메인별 독립 배포 불가 — 전체 재배포 필요
  - 특정 도메인 트래픽 급증 시 독립 스케일 아웃 불가
  - 컴파일 타임에 도메인 경계 강제 수단 없음 (패키지 규칙을 컨벤션으로 유지)

> [!TIP]
> **컴파일 레벨 강제 방안**: 패키지 의존성 규칙을 사람이 수동으로 체크하기 힘들 수 있습니다. 장기적으로 ArchUnit 테스트 코드를 추가하여 모듈 간 규칙 위배 시 빌드가 실패하도록 구성하는 것을 권장합니다.

---

## Options Comparison Matrix

| Criteria | 전통 모놀리스 | MSA | 모듈러 모놀리스 |
|---|---|---|---|
| **운영 복잡도** | 낮음 | 높음 | 낮음 |
| **도메인 경계** | ❌ 없음 | ✅ 서비스 격리 | ✅ 패키지 격리 |
| **독립 배포** | ❌ | ✅ | ❌ |
| **MSA 전환 준비** | ❌ 어려움 | — | ✅ 경계 유지 |
| **MVP 적합성** | ⚠️ 기술부채 | ❌ 과도 | ✅ |

---

[◀ 이전](ADR-005-spring-application-event.ko.md) | [메인 인덱스](../../README.ko.md) | [다음 ▶](ADR-007-deterministic-match-scoring.ko.md)

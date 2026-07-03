# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

---

## Wiki-First Rule

Before writing code, modifying docs, or running tests, load the matching wiki page.

- **Conventions index:** [wiki/conventions.md](wiki/conventions.md)
- **Task routing table:** [wiki/agent-tasks.md](wiki/agent-tasks.md) — maps any task to the wiki page(s) to read first
- **Architecture overview:** [wiki/architecture.md](wiki/architecture.md)

---

## Commands

```bash
# Build
./gradlew build

# All tests
./gradlew test

# Single test class
./gradlew test --tests "com.careeros.domain.resume.service.ResumeServiceTest"

# Single test method
./gradlew test --tests "com.careeros.domain.resume.service.ResumeServiceTest.uploadResume_validPdf_queuesUploadedEvent"

# Compile only (fast feedback)
./gradlew compileJava compileTestJava

# QueryDSL Q-type generation
./gradlew compileJava
```

Local infra (MongoDB 7, Redis 7.2, PostgreSQL 15):
```bash
docker-compose up -d
```

Tests that need DB containers use `BaseIntegrationTest` — containers start automatically via Testcontainers.

---

## Package Structure

```text
com.careeros
├── domain/{domain}/
│   ├── controller/    # REST — depends on service interface only
│   ├── service/       # XxxService interface + XxxServiceImpl
│   ├── repository/    # port interface + adapter (JPA or Mongo)
│   ├── entity/        # domain invariants — no framework deps
│   ├── dto/           # static inner record classes per use-case
│   └── event/         # domain events + @TransactionalEventListener listener
└── global/
    ├── ai/            # AiStructuredExtractor, EmbeddingClient, beanllm proxy
    ├── common/        # ApiResponse, CursorResponse<T>, RedisQueueConsumer
    ├── exception/     # DomainException(ErrorCode), GlobalExceptionHandler
    ├── lock/          # @DistributedLock AOP
    ├── security/      # JWT filter, @CurrentUser resolver
    └── storage/       # FileStorage port + S3 adapter
```

---

## Architecture at a Glance

**Spring Boot 3.3 modular monolith. Java 17. Infra: PostgreSQL (users/auth), MongoDB (everything else), Redis (cache/queue/lock).**

### Async event chain

```
Upload PDF
  → ResumeUploadedEvent (AFTER_COMMIT)
  → Redis queue:resume-analysis
  → ResumeAnalysisWorker (@Scheduled 1 s)
  → AiStructuredExtractor.analyzeResume()
  → Resume.markAnalyzed()
  → ResumeAnalyzedEvent
  → CandidateGraphBuilder.rebuild()
  → CandidateGraphUpdatedEvent
  → Match recalculation → Advisor refresh
```

Every async step goes through a Redis RPOP worker. Workers restore MDC (`traceId`, `userId`) from the queue message before calling service logic.

### Key constraints

- **Controllers** depend only on service interfaces. Never inject repositories directly.
- **Events** published inside a `@Transactional` scope are cancelled by rollback; listeners needing committed DB state use `@TransactionalEventListener(AFTER_COMMIT)`. Mongo-only services (collection, normalization, github sync, advisor worker) publish **without** a tx — their AFTER_COMMIT listeners MUST set `fallbackExecution = true` or the event is silently dropped.
- **Cache writes** happen only inside `@TransactionalEventListener(AFTER_COMMIT)` — never inside `@Transactional`.
- **`@DistributedLock`** must be the outer AOP interceptor (lower `@Order` value than `@Transactional`).
- **`@CurrentUser Long userId`** in controllers — never use a static `UserContext` inside service methods; receive `userId` as a parameter.

### AI calls

All LLM calls go through `global/ai/AiStructuredExtractor`. Structured output mode (JSON schema enforcement) is required — never free-text parsing. Validate raw JSON with `ResumeAnalysisValidator.validateRawJson()` before deserializing, then validate the deserialized result. AI failures must transition the entity to a `FAILED` state and publish a `*FailedEvent`.

### Repository port rule

Every repository interface whose entity is fetched by id defines:
```java
T getByIdOrThrow(String id);  // throws DomainException(ErrorCode.NOT_FOUND)
```
Append-only/log repositories (audit, digest records, GapRanker samples, collection runs)
are exempt — do not add dead lookup methods to them.

---

## Testing Tiers

| Tier | Annotation | Use for |
|------|-----------|---------|
| Unit | `@ExtendWith(MockitoExtension.class)` | Service logic, entity invariants, validators |
| Web slice | `@WebMvcTest` + `MockMvc` | Controller status codes, request mapping |
| Integration | `extends BaseIntegrationTest` | Repository queries, full async flows |

**Auth in tests:**
- `@WebMvcTest`: use `SecurityTestSupport.withUser(userId)` as a `RequestPostProcessor`
- `@SpringBootTest`: set `app.security.enabled=false` in `application-test.yml` + `X-User-Id` header
- Never use `@WithMockUser`

---

## Resume Domain — Current Enhancement Area

`Resume` (MongoDB) embeds `ResumeAnalysisResult` which holds:
`extractedSkillNames`, `workExperiences`, `educations`, `projects`, `warnings`

**Missing and under active TDD:**
- `ResumeAnalysisResult.Basics` (name, email, phone, summary, targetRole, links)
- `WorkExperience.description` field
- `ResumeStatus.NEEDS_REVIEW` (between ANALYZED and user-confirmed active)
- `PATCH /resumes/{id}/profile` — user confirmation endpoint
- Per-field `confidence` scores in `AnalysisResponse`

Read `wiki/backend/resume.md` and `wiki/backend/ai.md` before touching any resume or AI extraction code.

---

## Commit Convention

```
<type>(<scope>): <subject>
```
Types: `feat` `fix` `refactor` `test` `docs` `chore`
**No `Co-Authored-By` lines.**

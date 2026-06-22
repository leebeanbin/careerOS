# CareerOS Conventions

## Backend

Follow the `openFinance` style.

### Controller

- Depend on service interface only.
- Return `ApiResponse.success(data, "정적 메시지")`.
- Use `@Valid` for request bodies.
- Do not inject repositories or AI clients.

### Service

- Always create `XxxService` interface and `XxxServiceImpl`.
- Use `@Service`, `@RequiredArgsConstructor`, `@Transactional(readOnly = true)`, `@Slf4j`.
- Write methods override with explicit `@Transactional`.
- Publish events after state changes.
- Use `@DistributedLock` for duplicate-sensitive workflows.

#### Event publishing

Inject `ApplicationEventPublisher` and call `publishEvent()` after the aggregate is saved inside `@Transactional`:

```java
@Transactional
public void uploadResume(Long userId, MultipartFile file) {
    Resume resume = resumeRepository.save(Resume.create(userId, fileKey));
    eventPublisher.publishEvent(new ResumeUploadedEvent(resume.getId(), userId));
}
```

Rules:
- Publish events inside the same transaction so a rollback also discards the event.
- Listeners that depend on committed DB state must use `@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)`.
- Side-effect listeners (cache, audit, queue) must catch all exceptions and log — never propagate.

#### Distributed lock key format

`@DistributedLock` keys use SpEL with the format `"{domain}:#{#paramName}"`:

```java
@DistributedLock(key = "resume:#{#userId}")
public void analyze(Long userId) { ... }

@DistributedLock(key = "github-sync:#{#userId}")
public void sync(Long userId) { ... }

@DistributedLock(key = "match:#{#userId}")
public void recalculate(Long userId) { ... }

@DistributedLock(key = "collector:#{#source}")
public void run(JobSource source) { ... }
```

Use the domain name as the prefix, a colon separator, and the SpEL parameter reference.

#### Current user resolver

Resolve the authenticated user in controllers with `@CurrentUser`:

```java
@GetMapping("/me")
public ApiResponse<ResumeDto.Response> getMyResume(@CurrentUser Long userId) {
    return ApiResponse.success(resumeService.getResume(userId));
}
```

`@CurrentUser` is a method-parameter annotation backed by `CurrentUserArgumentResolver` in `global/security/`. It extracts `userId` from the `SecurityContext` principal. Do not call `UserContext.getUserId()` as a static utility inside service methods — receive `userId` as a method parameter passed from the controller.

### Repository

JPA pattern:

```text
XxxRepository port
XxxRepositoryAdapter
JpaXxxRepository
```

Mongo simple pattern:

```text
XxxRepository port
MongoXxxRepository implements XxxRepository
```

Mongo complex query pattern (Atlas Search, vector search, multi-field filters):

```text
XxxRepository port
MongoXxxRepositoryCustom (interface — declares complex methods)
MongoXxxRepositoryCustomImpl (implementation — MongoTemplate or Atlas Search pipeline)
MongoXxxRepository extends MongoRepository<T, ID>, MongoXxxRepositoryCustom
XxxRepositoryAdapter implements XxxRepository (delegates to MongoXxxRepository)
```

Use the complex pattern when: text search, vector search, or multi-filter pagination is needed.
See `domain/job/repository/` for the canonical example.

### Redis cache repository

```text
RedisXxxCacheRepository  — direct Redis ops, no service logic
```

Rules:
- Define key schema and TTL as constants in the class.
- Use `StringRedisTemplate` for string values, `RedisTemplate<String, T>` for objects.
- Atomic increment for counters.
- **Never call `RedisXxxCacheRepository` inside `@Transactional` methods** — only in `@TransactionalEventListener(AFTER_COMMIT)` listeners. Direct Redis writes inside transactions can leave cache and DB inconsistent if the transaction rolls back.

### DTO

Use one `XxxDto` file with static inner classes unless it becomes too large.

When a DTO accumulates more than ~5 inner classes, split by concern:

```text
JobDto               — core create/update/response for internal use
JobSearchDto         — lightweight fields for list/search API responses
JobAdminDto          — admin-only or internal fields (normalized fields, raw payload refs)
```

Do not expose `JobDto.Response` from search endpoints if it contains expensive fields (embeddings, full description) — use the lighter variant.

### AOP / Logging

`LoggingAspect` in `global/aop/` logs entry and exit for all service methods. Rules:

- Log method name and **argument count only** — never log argument values.
- This is a PII protection requirement: method parameters can contain `userId`, email addresses, file content, or AI prompt text.
- Log format: `[LoggingAspect] {ClassName}.{methodName}() called with {argCount} arg(s)` on entry; duration in ms on exit.
- `PerformanceLoggingAspect` (optional, same package) logs only methods that exceed a configurable threshold (default 500 ms).

Example compliant log statement:

```java
log.debug("[LoggingAspect] {}.{}() called with {} arg(s)",
    joinPoint.getTarget().getClass().getSimpleName(),
    joinPoint.getSignature().getName(),
    joinPoint.getArgs().length);
```

### Tests

- Entity/value object tests first.
- Service tests with mocked repositories.
- Controller tests with MockMvc.
- Repository integration tests when query behavior matters.
- Never use `@WithMockUser` — CareerOS does not use Spring Security's `Authentication` object at the service layer. Use `SecurityTestSupport.withUser(userId)` (a `RequestPostProcessor`) for `@WebMvcTest` slices, or set the `X-User-Id` header with `app.security.enabled=false` in `application-test.yml` for `@SpringBootTest` integration tests. See `docs/specs/16_Security_And_JWT_Spec.md` section 7 for the full pattern.

## AI

- Prompt behavior must be documented in `wiki/backend/ai.md`.
- Prompt changes require tests or fixtures.
- AI output must be schema-validated.
- AI failure must have fallback or explicit failed state.
- **Prefer provider structured output mode** (JSON schema enforcement at API level) over regex/string-slice extraction. Use string parsing only as a last resort for providers without structured output support.
- All numeric fields from AI responses must be coerced to the correct type — never assume `"0.9"` (string) will not appear where `0.9` (float) is expected.

## Commit

Use Conventional Commits.

Do not add `Co-Authored-By`.

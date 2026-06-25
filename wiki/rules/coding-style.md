# CareerOS Coding Style & Conventions

This guide establishes the coding standards, patterns, and quality requirements for the CareerOS backend codebase.

---

## 1. Backend Architecture & Components

We follow the `openFinance` style. The backend is structured cleanly into domain packages.

### Controller Rules
- **Dependencies:** Controllers depend on service interfaces only. Never inject repositories, database templates, or AI clients directly.
- **Responses:** Always return `ApiResponse.success(data, "정적 메시지")`.
- **Validation:** Use `@Valid` for request bodies.

### Service Rules
- **Interfaces:** Always create `XxxService` interface and `XxxServiceImpl` implementation.
- **Annotations:** Use `@Service`, `@RequiredArgsConstructor`, `@Transactional(readOnly = true)`, and `@Slf4j`.
- **Transactional Writes:** Explicitly mark write methods with `@Transactional`.
- **Event-Driven:** Publish events after state changes.
- **Distributed Locks:** Use `@DistributedLock` for duplicate-sensitive workflows.

#### Event Publishing Pattern
Inject `ApplicationEventPublisher` and call `publishEvent()` after the aggregate is saved inside a transaction:
```java
@Transactional
public void uploadResume(Long userId, MultipartFile file) {
    Resume resume = resumeRepository.save(Resume.create(userId, fileKey));
    eventPublisher.publishEvent(new ResumeUploadedEvent(resume.getId(), userId));
}
```
- **Rules:**
  - Publish events inside the same transaction so a rollback also discards the event.
  - Listeners that depend on committed DB state must use `@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)`.
  - Side-effect listeners (cache, audit, queue) must catch all exceptions and log — never propagate exceptions that break the transaction.

#### Distributed Lock Key Format
`@DistributedLock` keys use SpEL with the format `"{domain}:#{#paramName}"`:
```java
@DistributedLock(key = "resume:#{#userId}")
public void analyze(Long userId) { ... }

@DistributedLock(key = "github-sync:#{#userId}")
public void sync(Long userId) { ... }
```

#### Current User Resolver
Resolve the authenticated user in controllers with `@CurrentUser`:
```java
@GetMapping("/me")
public ApiResponse<ResumeDto.Response> getMyResume(@CurrentUser Long userId) {
    return ApiResponse.success(resumeService.getResume(userId));
}
```
- `@CurrentUser` extracts `userId` from the `SecurityContext` principal. Do not call `UserContext.getUserId()` as a static utility inside service methods — receive `userId` as a method parameter passed from the controller.

---

## 2. Persistence & Caching Patterns

### Repository Types

- **JPA Pattern:**
  ```text
  XxxRepository (interface/port)
  XxxRepositoryAdapter (implements XxxRepository, delegates to JpaXxxRepository)
  JpaXxxRepository (extends JpaRepository)
  ```
- **Mongo Simple Pattern:**
  ```text
  XxxRepository (interface/port)
  MongoXxxRepository (implements XxxRepository)
  ```
- **Mongo Complex Pattern (Atlas Search, multi-field filters):**
  ```text
  XxxRepository (interface/port)
  MongoXxxRepositoryCustom (interface — declares complex methods)
  MongoXxxRepositoryCustomImpl (implementation — MongoTemplate)
  MongoXxxRepository extends MongoRepository<T, ID>, MongoXxxRepositoryCustom
  XxxRepositoryAdapter (delegates to MongoXxxRepository)
  ```
  Use the complex pattern when text search, vector search, or multi-filter pagination is needed. See `domain/job/repository/` for the canonical example.

### Redis Cache Repository
- **Name:** `RedisXxxCacheRepository` — direct Redis ops, no service logic.
- **Rules:**
  - Define key schema and TTL as constants in the class.
  - Use `StringRedisTemplate` for string values, `RedisTemplate<String, T>` for objects.
  - **Never call `RedisXxxCacheRepository` inside `@Transactional` methods** — only in `@TransactionalEventListener(AFTER_COMMIT)` listeners to keep DB and cache consistent.

---

## 3. Data Transfer Objects (DTOs)

- Use one `XxxDto` file with static inner classes unless it becomes too large.
- When a DTO accumulates more than ~5 inner classes, split by concern:
  - `JobDto` — core create/update/response for internal use.
  - `JobSearchDto` — lightweight fields for list/search API responses.
  - `JobAdminDto` — admin-only or internal fields.

---

## 4. AOP & Logging

`LoggingAspect` in `global/aop/` logs entry and exit for all service methods.
- Log method name and **argument count only** — never log argument values (PII protection).
- Log format: `[LoggingAspect] {ClassName}.{methodName}() called with {argCount} arg(s)` on entry; duration in ms on exit.

---

## 5. Testing Guidelines

- **Entity / Value Object tests:** Write unit tests for invariants and methods.
- **Service tests:** Write service tests with mocked repositories.
- **Controller tests:** Write slice tests with MockMvc.
- **Repository integration tests:** Verify queries against testcontainers/databases.
- **Auth verification in tests:** Do not use `@WithMockUser`. Use `SecurityTestSupport.withUser(userId)` (a `RequestPostProcessor`) for `@WebMvcTest` slices, or set the `X-User-Id` header with `app.security.enabled=false` in `application-test.yml` for `@SpringBootTest` integration tests.

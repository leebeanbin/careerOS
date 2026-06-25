# Pull Request Review Checklist

Use this checklist during PR reviews or agent self-audits to ensure the code matches the project standards.

---

## 🔍 Core Review Checklist

### 1. Controllers & Security
- [ ] Controller depends only on the Service interface (no direct repository injection).
- [ ] User ID is resolved via `@CurrentUser Long userId` parameter (no static UserContext calls in services).
- [ ] Endpoints returning list payloads use standard cursor parameters (`CursorRequest`).
- [ ] Admin actions are protected using `@PreAuthorize("hasRole('ADMIN')")`.

### 2. Services & Transactions
- [ ] Writes are annotated with `@Transactional`.
- [ ] Service changes that affect aggregates publish domain events before transaction commit.
- [ ] No Redis Cache (`RedisXxxCacheRepository`) operations are performed inside `@Transactional` methods (instead, use `@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)`).

### 3. Repositories & Exceptions
- [ ] Database repository adapters catch persistence misses and throw a `DomainException` with a specific `ErrorCode`.
- [ ] Composite MongoDB queries are placed in Custom repositories (`XxxRepositoryCustomImpl`).

### 4. Logging & AOP
- [ ] LoggingAspect is configured and does NOT print sensitive argument values (print argument count only).

### 5. AI/LLM Integration
- [ ] API structured output JSON schemas are enforced and validated.
- [ ] Raw numeric and boolean types returned from LLMs are explicitly coerced (e.g. `Double`, `Integer`, `Boolean`).
- [ ] Fallback paths (e.g., rule-based generators) are available in case AI provider fails.

### 6. Testing
- [ ] Slice and Integration tests do NOT use Spring Security `@WithMockUser`.
- [ ] MockMvc slice tests use `SecurityTestSupport.withUser(userId)`.
- [ ] Full gradle build (`./gradlew test`) passes successfully.

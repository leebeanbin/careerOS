# CareerOS Package & Project Structure

We follow the openFinance project layout structure. All code files must reside under their appropriate package directories.

---

## 1. Domain-Driven Layout

Every domain feature has its own package structure under `com.careeros.domain.{domain}/`:

```text
domain/{domain}/
├── controller/     # Exposes REST endpoints, validates inputs, depends on Service interface only
├── service/        # Handles transaction boundaries, enforces domain rules, publishes events
├── repository/     # Maps ports and adapters (JPA and custom MongoDB queries)
├── entity/         # Enforces domain invariants and invariants logic
├── dto/            # Flat, static record DTO definitions
└── event/          # Outbound domain events published on state changes
```

---

## 2. Global Module Layout

Shared and cross-cutting modules reside under `com.careeros.global/`:

- `common/` — Common API envelopes (`ApiResponse`), `CursorRequest`, `CursorResponse<T>` (with `paginate()` helper), `CursorEncoder` (with `safeDecodeLastId()`), `EnumUtils.parse()`, `RedisQueueConsumer`.
- `exception/` — Global exception handlers, `DomainException`, `ErrorCode`.
- `security/` — JWT provider, authentication filters, `@CurrentUser` resolver.
- `lock/` — Distributed lock annotation and AOP aspect.
- `config/` — Configuration properties and Bean definitions.
- `aop/` — Structured logging aspect, metrics.
- `ai/` — OpenAI/Claude provider implementations, harness orchestration engine.
- `storage/` — File storage adapters.

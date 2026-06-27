# Extending CareerOS

## New Backend Domain Checklist

```text
[ ] domain/{name}/entity — enforce invariants, no framework deps
[ ] domain/{name}/dto/{Name}Dto.java — static inner classes per use case
[ ] domain/{name}/repository/{Name}Repository.java — port interface with getByIdOrThrow()
[ ] Adapter or Mongo repository implementation
[ ] If complex queries needed: MongoXxxRepositoryCustom + MongoXxxRepositoryCustomImpl
[ ] If Redis cache needed: RedisXxxCacheRepository with key schema and TTL constant
[ ] domain/{name}/service/{Name}Service.java
[ ] domain/{name}/service/{Name}ServiceImpl.java — @Transactional(readOnly=true), publish events
[ ] domain/{name}/controller/{Name}Controller.java — depends on service interface only
[ ] Use @CurrentUser in controller methods that need the authenticated user principal
[ ] If new annotation resolver added: register in global/security (HandlerMethodArgumentResolver)
[ ] domain/{name}/event — events, @TransactionalEventListener(AFTER_COMMIT) listener
[ ] If async work needed: domain/{name}/worker/{Name}Worker.java + queue message record
[ ] If worker emits MDC fields: add new field key to LoggingAspect MDC documentation
[ ] If domain needs duplicate protection: register @DistributedLock key pattern in lock key catalogue
[ ] If domain has taxonomy/config: add DataInitializer seed data class under global/config
[ ] If domain emits user-visible events: add entry to NotificationType enum
[ ] If domain uses AI: add entry to AiFailureType enum and document fallback in wiki/backend/ai.md
[ ] ErrorCode entries with (code, message, HttpStatus) constructor
[ ] Controller test (@WebMvcTest + MockMvc)
[ ] Service test (@ExtendWith(MockitoExtension) with mocked repository)
[ ] Entity/value object test (plain JUnit 5)
[ ] Repository integration test if custom query (@DataMongoTest + Testcontainers)
[ ] Add domain section to docs/specs/08_Backend_Class_Blueprint.md
[ ] Wiki page update in wiki/backend/{name}.md
[ ] agent-tasks.md routing row
```

## Pick the Nearest Pattern

```text
Relational consistency       -> User/Auth domain (JPA + PostgreSQL)
Document persistence         -> Resume/Candidate domain (MongoDB)
External AI                  -> global/ai harness, AiStructuredExtractorImpl
Extensible parsers/connectors -> Collector strategy pattern (domain/collector/)
Side effects after write      -> @TransactionalEventListener + Redis queue worker
```

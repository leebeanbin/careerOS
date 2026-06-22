# Agent Task Routing

Before starting a task, read the matching wiki pages.

| Task | Read First |
|---|---|
| Resume upload or parsing | [backend/resume.md](backend/resume.md), [backend/ai.md](backend/ai.md) |
| Resume set-active / default resume | [backend/resume.md](backend/resume.md) |
| Candidate Graph changes | [backend/candidate.md](backend/candidate.md) |
| GitHub sync or repo analysis | [backend/github.md](backend/github.md), [backend/ai.md](backend/ai.md) |
| GitHub disconnect / sync status poll | [backend/github.md](backend/github.md) |
| Job schema or search | [backend/job.md](backend/job.md) |
| Job Atlas Search / custom query | [backend/job.md](backend/job.md), [architecture.md](architecture.md) |
| Job collector source | [backend/collector.md](backend/collector.md), [backend/sources.md](backend/sources.md) |
| API/web crawling source review | [backend/sources.md](backend/sources.md) |
| Matching score logic | [backend/matching.md](backend/matching.md) |
| Advisor dashboard/report | [backend/advisor.md](backend/advisor.md), [backend/ai.md](backend/ai.md) |
| Advisor report list / history | [backend/advisor.md](backend/advisor.md) |
| Redis cache pattern | [architecture.md](architecture.md) |
| Event listener / cache invalidation | [architecture.md](architecture.md) |
| Repository port / getByIdOrThrow | [architecture.md](architecture.md) |
| ErrorCode definition | [architecture.md](architecture.md) |
| Error logging / monitoring / metrics | [../docs/specs/15_Observability_And_Logging_Spec.md](../docs/specs/15_Observability_And_Logging_Spec.md) |
| LoggingAspect / MDC / traceId | [../docs/specs/15_Observability_And_Logging_Spec.md](../docs/specs/15_Observability_And_Logging_Spec.md) |
| Structural log fields / MDC key addition | [../docs/specs/15_Observability_And_Logging_Spec.md](../docs/specs/15_Observability_And_Logging_Spec.md) |
| JWT / security / auth | [../docs/specs/16_Security_And_JWT_Spec.md](../docs/specs/16_Security_And_JWT_Spec.md) |
| Token reissue / refresh rotation | [../docs/specs/16_Security_And_JWT_Spec.md](../docs/specs/16_Security_And_JWT_Spec.md) |
| Security test pattern / auth slice test | [../docs/specs/16_Security_And_JWT_Spec.md](../docs/specs/16_Security_And_JWT_Spec.md) |
| GlobalExceptionHandler / ApiResponse | [../docs/specs/16_Security_And_JWT_Spec.md](../docs/specs/16_Security_And_JWT_Spec.md) |
| Enum serialization / DomainException | [../docs/specs/16_Security_And_JWT_Spec.md](../docs/specs/16_Security_And_JWT_Spec.md) |
| DistributedLockAspect / @DistributedLock | [../docs/specs/16_Security_And_JWT_Spec.md](../docs/specs/16_Security_And_JWT_Spec.md) |
| Taxonomy / skill normalization / seed data | [backend/taxonomy.md](backend/taxonomy.md) |
| Notification delivery / NotificationEventListener | [backend/notification.md](backend/notification.md) |
| Worker class / Redis queue consumer | [../docs/specs/08_Backend_Class_Blueprint.md](../docs/specs/08_Backend_Class_Blueprint.md) section 15 |
| Notification domain | [../docs/specs/08_Backend_Class_Blueprint.md](../docs/specs/08_Backend_Class_Blueprint.md) section 14 |
| application.yml properties | [../docs/specs/03_Backend_Architecture.md](../docs/specs/03_Backend_Architecture.md) section 24 |
| File storage / file key rules | [../docs/specs/03_Backend_Architecture.md](../docs/specs/03_Backend_Architecture.md) section 25 |
| Test slice setup / Testcontainers | [../docs/specs/03_Backend_Architecture.md](../docs/specs/03_Backend_Architecture.md) section 26 |
| Cursor pagination encoding | [../docs/specs/03_Backend_Architecture.md](../docs/specs/03_Backend_Architecture.md) section 6 |
| AI provider or prompt | [backend/ai.md](backend/ai.md) |
| New backend domain | [extending.md](extending.md), [architecture.md](architecture.md) |
| Code style uncertainty | [conventions.md](conventions.md) |

## Karpathy-Style Context Rule

Treat the wiki as the repo's long-term working memory.

When a behavior decision is made, add it to the wiki.

When code and wiki disagree, fix the wiki or the code in the same change.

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
| Error logging / monitoring / metrics | [../docs/infra/monitoring/logging-fields.md](../docs/infra/monitoring/logging-fields.md) |
| LoggingAspect / MDC / traceId | [../docs/infra/monitoring/logging-fields.md](../docs/infra/monitoring/logging-fields.md) |
| Structural log fields / MDC key addition | [../docs/infra/monitoring/logging-fields.md](../docs/infra/monitoring/logging-fields.md) |
| JWT / security / auth | [../docs/backend/security/security-config.md](../docs/backend/security/security-config.md) |
| Token reissue / refresh rotation | [../docs/backend/security/security-config.md](../docs/backend/security/security-config.md) |
| Security test pattern / auth slice test | [../docs/backend/security/security-config.md](../docs/backend/security/security-config.md) |
| GlobalExceptionHandler / ApiResponse | [../docs/backend/security/security-config.md](../docs/backend/security/security-config.md) |
| Enum serialization / DomainException | [../docs/backend/security/security-config.md](../docs/backend/security/security-config.md) |
| DistributedLockAspect / @DistributedLock | [../docs/backend/security/security-config.md](../docs/backend/security/security-config.md) |
| Taxonomy / skill normalization / seed data | [backend/taxonomy.md](backend/taxonomy.md) |
| Notification delivery / NotificationEventListener | [backend/notification.md](backend/notification.md) |
| Worker class / Redis queue consumer | [../docs/backend/architecture/system-overview.md](../docs/backend/architecture/system-overview.md) |
| Notification domain | [backend/notification.md](backend/notification.md) |
| application.yml properties | [../docs/backend/architecture/system-overview.md](../docs/backend/architecture/system-overview.md) |
| File storage / file key rules | [../docs/backend/architecture/system-overview.md](../docs/backend/architecture/system-overview.md) |
| Test slice setup / Testcontainers | [conventions.md](conventions.md) |
| Cursor pagination encoding | [../docs/decision-log/DL-001-cursor-pagination.md](../docs/decision-log/DL-001-cursor-pagination.md) |
| AI provider or prompt | [backend/ai.md](backend/ai.md) |
| New backend domain | [extending.md](extending.md), [architecture.md](architecture.md) |
| Code style uncertainty | [conventions.md](conventions.md) |

## Karpathy-Style Context Rule

Treat the wiki as the repo's long-term working memory.

When a behavior decision is made, add it to the wiki.

When code and wiki disagree, fix the wiki or the code in the same change.

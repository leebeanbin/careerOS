# CareerOS Specification Index

CareerOS is an AI Career Advisor for developers. It analyzes a user's resume, GitHub repositories, projects, preferences, and job market data, then continuously recommends jobs, skill gaps, and next actions.

## Document Set

1. [01_Product_Specification.md](./01_Product_Specification.md)
   - Product vision, users, core flows, requirements, MVP scope, roadmap.

2. [02_Domain_Design.md](./02_Domain_Design.md)
   - DDD bounded contexts, aggregates, entities, value objects, domain events, invariants.

3. [03_Backend_Architecture.md](./03_Backend_Architecture.md)
   - Spring Boot package structure, API design, cursor pagination (encoding), standard response, error handling, security, testing, application.yml configuration, file storage key rules, test slice strategy (Testcontainers, WireMock, @DataMongoTest).

4. [04_AI_Architecture.md](./04_AI_Architecture.md)
   - Resume parsing, GitHub analysis, job normalization, matching, advisor generation, prompt boundaries.

5. [05_Data_Engineering.md](./05_Data_Engineering.md)
   - Job collectors, batch pipeline, MongoDB schema, indexes, vector search, Redis queues, observability.

6. [06_Implementation_Roadmap.md](./06_Implementation_Roadmap.md)
   - Build milestones, issue breakdown, testing priorities, MVP exit criteria.

7. [07_OpenFinance_Aligned_System_Structure.md](./07_OpenFinance_Aligned_System_Structure.md)
   - CareerOS repository, package, persistence, event, and wiki structure aligned to `openFinance`.

8. [08_Backend_Class_Blueprint.md](./08_Backend_Class_Blueprint.md)
   - Concrete backend class list by domain: auth, user, resume, candidate, github, job, collector, matching, advisor, taxonomy, audit, notification, worker classes, queue message records, and test class annotations.
   - ErrorCode enum with full code table: Base(S000,E001-E004,E502,E999), Candidate&Resume(C001-C008), Job(J001-J004), Match(M001-M003), GitHub(G001-G003), Advisor(A001-A002), System(SYS001-SYS003).
   - User domain APIs clarification: signup belongs to `AuthController`, `UserController` handles GET/PATCH/DELETE /me only.

9. [09_OpenFinance_Code_Quality_Analysis.md](./09_OpenFinance_Code_Quality_Analysis.md)
   - Analysis of how `openFinance` code is structured and which patterns CareerOS should copy.

10. [10_API_Contract_Specification.md](./10_API_Contract_Specification.md)
    - Concrete REST API contracts, request/response bodies, and error cases.
    - All response examples use `ApiResponse<T>` format (status/code/message/data/traceId). Deprecated `{success, message, data}` wrappers removed.
    - Error tables include ErrorCode values with prefix codes (e.g., C003, G001, A001).

11. [11_Database_Index_And_Migration_Spec.md](./11_Database_Index_And_Migration_Spec.md)
    - PostgreSQL tables, MongoDB collections, Atlas indexes, Redis keys, and migration order.
    - GitHub OAuth token storage clarified: stored in MongoDB `github_profiles` (AES-256 encrypted), NOT in a PostgreSQL table.
    - Added `github_sync_statuses` collection and indexes (backs `GET /api/v1/github/sync/{syncId}`).
    - Resume document updated with `active` and `fileSizeBytes` fields.
    - `github_repository_analyses` updated with `included` index.

12. [12_Runtime_Flow_And_Sequence_Spec.md](./12_Runtime_Flow_And_Sequence_Spec.md)
    - Runtime sequences for resume, GitHub, collection, matching, advisor, and apply flows.
    - §2: GitHub Sync flow updated — now stores `GithubSyncStatus` immediately (syncId returned to client) and runs analysis async in `GithubSyncWorker`.
    - §10: GitHub Connect flow clarified — Mode A (OAuth code exchange) and Mode B (public username), aligned with spec 10 §4.
    - §11: Token reissue URL corrected to `POST /api/v1/auth/reissue`; flow updated to use `RedisTokenRepository` (not `RefreshTokenRepository`).
    - §12: Advisor report polling flow (async generation, client polling until COMPLETED/FAILED).
    - §13: Staleness rules — triggers for Candidate Graph, Job, and Advisor cache staleness.

13. [13_Service_Pseudocode_And_Implementation_Detail.md](./13_Service_Pseudocode_And_Implementation_Detail.md)
    - Implementation-level pseudocode for core services.
    - §7 MatchCalculator: score weights annotated (sum = 1.00).
    - §12 TaxonomyService: `resolveSkillOrThrow` corrected to use `RESOURCE_NOT_FOUND` (no SKILL_NOT_FOUND in current ErrorCode enum).
    - §9: AdvisorReportGenerator (AI call with schema validation, fallback on AiCallException).
    - §10: Rule-Based Advisor Fallback (deterministic headline and NextAction list).
    - §11: NotificationService (createNotification overloads, list cursor-paginated, markRead with FORBIDDEN check).
    - §13: ResumeAnalysisWorker (MDC from message, DistributedLock on service, exception isolation).
    - §14: JobNormalizationWorker (validate inside normalizer, NEEDS_REVIEW state, ACTIVE-only event publish).

14. [14_Job_Source_API_And_Web_Collection_Spec.md](./14_Job_Source_API_And_Web_Collection_Spec.md)
    - Source-by-source API/web collection definitions, endpoint contracts, auth, risk, and crawler policy.

15. [15_Observability_And_Logging_Spec.md](./15_Observability_And_Logging_Spec.md)
    - Structured logging, MDC propagation, LoggingAspect, error logging policy, metrics, health checks, alerting thresholds, sensitive data masking.
    - §12: Structured log fields per domain event (required fields for each @TransactionalEventListener log entry).
    - §13: traceId in every API response — canonical `ApiResponse<T>` format with status/code/message/data/traceId.
    - §15: Implementation checklist updated with specific class references and cross-spec links.

16. [16_Security_And_JWT_Spec.md](./16_Security_And_JWT_Spec.md)
    - ApiResponse structure, JWT whitelist strategy, refresh token rotation, RedisTokenRepository, JwtAuthenticationFilter, SecurityConfig, GlobalExceptionHandler (all 9 types), LoggingAspect (PII-safe), DistributedLockAspect (SpEL), enum serialization and UNKNOWN policy.
    - §2 (subsection): @CurrentUser annotation and CurrentUserArgumentResolver — controller userId extraction pattern and WebConfig registration.
    - §7: Security Test Patterns — @WebMvcTest UserContext population, X-User-Id header approach, testing 401/403, rule against @WithMockUser.
    - §8: Implementation Checklist with full ErrorCode table (C001-C008, G001-G003, A001-A002, E502, SYS001-SYS003).

## MVP Definition

The first version should prove one core loop:

```text
Resume PDF + GitHub
    -> Candidate Graph
    -> Job Collection
    -> Job Normalization
    -> Match Calculation
    -> AI Advisor Dashboard
    -> Apply Link
```

## Primary Engineering Principles

- Simple DDD by domain package, not over-engineered layered ceremony.
- SOLID object-oriented design with clear responsibility boundaries.
- TDD for domain logic, matching logic, parsing rules, and API contracts.
- Batch-driven near-real-time job ingestion.
- AI is used for extraction, normalization, explanation, and advisory output, not as the primary search engine.
- MongoDB Atlas Search and Vector Search power retrieval and matching.

# openFinance Code Quality Analysis for CareerOS v1.0

This document analyzes how `openFinance` is written and identifies which coding patterns CareerOS should copy.

The goal is not to copy the finance domain. The goal is to copy the engineering discipline.

## 1. High-Level Assessment

`openFinance` is well structured because it consistently applies a small number of rules:

- Domain packages are business-oriented.
- Controllers are thin.
- Services orchestrate use cases.
- Entities and value objects protect business invariants.
- Repository ports hide persistence details.
- Repository adapters translate missing data into domain exceptions.
- Events decouple side effects.
- Tests focus on domain behavior first.
- AI is abstracted behind provider configuration and fallback behavior.
- Wiki pages preserve context for future developers and agents.

CareerOS should preserve this style.

## 2. Package Design Pattern

Observed pattern:

```text
domain/{domain}/
  controller/
  service/
  repository/
  entity/
  dto/
  event/
global/
  common/
  exception/
  security/
  lock/
  config/
  aop/
```

Why it works:

- A developer can open one domain folder and understand the whole feature.
- It avoids horizontal layer sprawl such as `controller/*`, `service/*`, `repository/*`.
- It makes wiki mapping simple: `wiki/backend/budget.md` maps to `domain/budget`.

CareerOS application:

```text
domain/resume
domain/candidate
domain/github
domain/job
domain/collector
domain/matching
domain/advisor
domain/taxonomy
domain/audit
```

## 3. Controller Quality

Observed style:

- Controller calls service interface.
- Controller returns `ApiResponse`.
- Controller has no business logic.
- Request DTOs use `@Valid`.
- Ownership checks can happen near controller boundary when simple.

CareerOS rule:

```java
@PostMapping
public ApiResponse<ResumeDto.UploadResponse> upload(@RequestPart MultipartFile file) {
    return ApiResponse.success(
        resumeService.uploadResume(UserContext.getUserId(), file),
        "이력서 업로드가 완료되었습니다."
    );
}
```

Do not:

```java
// Wrong
resumeRepository.save(...)
aiClient.call(...)
matchCalculator.calculate(...)
```

inside a controller.

## 4. Service Quality

Observed example:

`BudgetServiceImpl` does the following:

- Loads aggregate from repository.
- Creates value objects.
- Calls aggregate behavior.
- Saves aggregate.
- Publishes event.
- Uses distributed lock for concurrency-sensitive operations.

Why this is good:

- Service does not manually mutate raw fields.
- Domain rules stay in entity/value object methods.
- Event publishing makes follow-up work explicit.
- Locking is declarative.

CareerOS equivalent:

```text
ResumeServiceImpl.uploadResume()
  -> validate file
  -> store file
  -> save Resume(status=UPLOADED)
  -> publish ResumeUploadedEvent

ResumeAnalysisServiceImpl.analyze()
  -> extract text
  -> call AI parser
  -> validate schema
  -> save analysis
  -> publish ResumeAnalyzedEvent

CandidateServiceImpl.rebuildGraph()
  -> load resume evidence
  -> load GitHub evidence
  -> build CandidateGraph
  -> save graph
  -> publish CandidateGraphUpdatedEvent
```

## 5. Entity and Value Object Quality

Observed examples:

- `MonthlyBudget` owns allocation rules.
- `Money` rejects negative values and exposes arithmetic methods.
- `TargetMonth` likely validates month format.

Why this is good:

- Invalid state is blocked at construction or method call.
- Tests can verify business behavior without Spring.
- Service code becomes smaller.

CareerOS should create similar value objects:

```text
SkillConfidence
MatchScore
CandidateGraphVersion
ResumeFileKey
JobSourceId
ApplyUrl
ContentHash
SkillWeight
```

Example rule:

```text
MatchScore must be 0..100.
SkillConfidence must be 0.0..1.0.
ContentHash must not be blank.
ApplyUrl must be valid URL when present.
```

## 6. Repository Adapter Quality

Observed pattern:

```text
BudgetRepository port
BudgetRepositoryAdapter
JpaBudgetRepository
```

The adapter owns:

- Persistence delegation.
- `getByIdOrThrow`.
- DomainException creation.

Why this is good:

- Service code does not repeat not-found handling.
- Spring Data repository is not injected everywhere.
- Persistence technology remains replaceable.

CareerOS mapping:

```text
UserRepositoryAdapter -> PostgreSQL user
ResumeRepository/MongoResumeRepository -> Mongo document
JobRepository/MongoJobRepository -> Mongo document
MatchRepository/MongoMatchRepository -> Mongo document
```

Rule:

- If repository needs custom not-found errors or query composition, use adapter.
- If Mongo repository is simple save/find/page, it may directly implement the port like `openFinance` audit repositories.

## 7. DTO Quality

Observed pattern:

`BudgetDto` groups request and response classes as inner static classes.

Why it works:

- Domain DTOs are easy to find.
- Request validation is close to API shape.
- It avoids too many tiny files.

CareerOS rule:

```text
ResumeDto.UploadResponse
ResumeDto.AnalysisResponse
GithubDto.ConnectRequest
JobDto.SearchRequest
JobDto.SearchItemResponse
MatchDto.DetailResponse
AdvisorDto.DashboardResponse
```

Use Bean Validation for request DTOs.

## 8. Exception Quality

Observed pattern:

- `DomainException` carries `ErrorCode`.
- `GlobalExceptionHandler` converts exceptions into `ApiResponse.error`.
- Validation exceptions are normalized.
- Unknown exceptions are logged and hidden behind internal server error.

CareerOS should copy this exactly.

Required CareerOS errors:

```text
RESUME_NOT_FOUND
INVALID_RESUME_FORMAT
RESUME_TOO_LARGE
GITHUB_SYNC_FAILED
JOB_NOT_FOUND
MATCH_NOT_FOUND
CANDIDATE_GRAPH_NOT_READY
AI_PROVIDER_FAILED
AI_INVALID_RESPONSE
COLLECTOR_FAILED
```

## 9. Event Quality

Observed pattern:

- Domain service publishes events after state changes.
- Event listeners handle audit/cache/side effects.
- Wiki explicitly warns against direct transactional Redis writes when consistency matters.

CareerOS application:

```text
ResumeUploadedEvent
  -> queue resume analysis

ResumeAnalyzedEvent
  -> rebuild Candidate Graph

CandidateGraphUpdatedEvent
  -> queue match recalculation
  -> queue advisor refresh

JobNormalizedEvent
  -> queue match recalculation for likely candidates

ApplyClickedEvent
  -> audit log
  -> analytics event
```

Rule:

- Side effects should be event-driven.
- Audit should never be called directly from services.
- If event depends on DB commit, use after-commit listener.

## 10. Strategy Pattern Quality

Observed pattern:

`SmsParsingEngine` receives a list of `SmsParser` implementations and selects the first parser whose `supports()` returns true, with fallback.

Why this is good:

- New parser = new class.
- Existing engine does not change.
- Supports Open/Closed Principle.

CareerOS equivalent:

### Job Collectors

```java
public interface JobCollector {
    boolean supports(JobSource source);
    List<RawJobPayload> collect(JobCollectionRequest request);
}
```

Implementations:

```text
GreenhouseCollector
LeverCollector
AshbyCollector
SaraminCollector
```

### Resume Text Extractors

```text
EmbeddedPdfTextExtractor
OcrTextExtractor
FallbackTextExtractor
```

### AI Providers

```text
OpenAiCompatibleAiClient
ClaudeAiClient
RuleBasedAdvisorFallback
```

## 11. Test Quality

Observed tests:

- Entity tests assert domain behavior.
- Tests check exact `ErrorCode`.
- Tests are readable with `@DisplayName`.
- Service and controller tests exist separately.

CareerOS test priority:

1. Value object tests.
2. Entity/aggregate tests.
3. Domain service tests.
4. ServiceImpl tests with mocked repositories.
5. Controller tests with MockMvc.
6. Repository integration tests.

Example:

```text
MatchScoreTest
CandidateGraphTest
MatchCalculatorTest
ResumeServiceTest
JobControllerTest
MongoJobRepositoryTest
```

## 12. AI Code Quality

Observed AI pattern in `Insight`:

- Provider selected by configuration.
- OpenAI-compatible API used as default abstraction.
- Claude handled as special provider.
- Empty API key handled.
- AI failure falls back to deterministic rule-based insights.
- Prompt asks for strict JSON.
- Parser tolerates extra text by extracting JSON array.

CareerOS should copy and strengthen this:

```text
AI_PROVIDER=openai|claude
AI_BASE_URL=http://localhost:11434/v1
AI_MODEL=qwen2.5:7b
AI_API_KEY=
ANTHROPIC_API_KEY=
```

CareerOS fallbacks:

- Resume parse AI failure -> store failed state with reason.
- Job normalize AI failure -> mark `NEEDS_REVIEW`.
- Advisor AI failure -> build rule-based advisor summary.
- Match explanation AI failure -> use deterministic explanation template.

## 13. Weak Points to Avoid Copying Blindly

Some `openFinance` patterns should be improved for CareerOS:

### Direct Redis writes in service

Some service methods update Redis directly after DB changes. The wiki says event-after-commit is preferred for consistency. CareerOS should be stricter:

- Transactional state change first.
- Event after commit.
- Cache update listener second.

### DTO inner-class growth

Inner DTO classes are convenient, but very large domains can become hard to navigate. CareerOS can keep the pattern but split if a DTO exceeds practical size:

```text
JobDto
JobSearchDto
JobAdminDto
```

### AI parsing by string slicing

Extracting JSON from free text is pragmatic, but CareerOS should prefer structured output mode where supported and schema validation always.

## 14. CareerOS Coding Rules Derived from openFinance

1. Domain object owns business invariants.
2. Service owns use case orchestration.
3. Repository adapter owns persistence error translation.
4. Controller owns HTTP boundary only.
5. Event listener owns side effects.
6. Strategy interface owns extensibility.
7. Wiki owns project memory and AI usage rules.
8. Tests prove domain rules before infrastructure.
9. AI always has validation and fallback.
10. Every new domain must copy the nearest existing domain pattern.

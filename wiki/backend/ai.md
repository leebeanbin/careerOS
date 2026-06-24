# AI Usage

CareerOS uses AI through a wiki-documented, provider-abstracted, fallback-safe design.

This is the Karpathy-style rule for this project: prompts, assumptions, examples, failure modes, and model routing live here so future agents do not rediscover them from code.

## Provider Configuration

```yaml
app:
  ai:
    provider: ${AI_PROVIDER:openai}      # openai (or any non-mock value) | mock
    beanllm-url: ${BEANLLM_URL:http://localhost:8002}   # internal beanllm proxy URL
    model:
      extraction: gpt-4o-mini
      advisor: gpt-4o
      embedding: text-embedding-3-small
      vision: gpt-4o
    timeout-seconds: 30
    max-retries: 2
```

`provider != mock` — activates `BeanllmAiClient` and `BeanllmEmbeddingClient`.  
Both connect to the internal **beanllm** proxy service at `app.ai.beanllm-url`.  
- `BeanllmAiClient` → `POST /ai/complete` (text generation)
- `BeanllmEmbeddingClient` → `POST /ai/embed` (vector embedding)

`provider=mock` — `BeanllmAiClient` and `BeanllmEmbeddingClient` are not registered.  
`StubAiStructuredExtractor` (always returns hardcoded stub data) and `StubEmbeddingClient` (returns zero vector) take over.  
Used in all test profiles (`application-test.yml`).

### BeanllmAiClient

`global/ai/BeanllmAiClient.java` — single active `AiClient` implementation.

```
POST {beanllm-url}/ai/complete
  Request: { model, system, content, image_base64 }
  Response: { content, tokens_used }

Timeout: app.ai.timeout-seconds × 1000 ms (connect + read)

Error mapping:
  HTTP 429 → AiCallException(RATE_LIMIT)
  HTTP 4xx → AiCallException(PROVIDER_ERROR)
  HTTP 5xx → AiCallException(PROVIDER_ERROR)
  ResourceAccessException → AiCallException(TIMEOUT)
  JSON parse failure → AiCallException(INVALID_JSON)
```

### BeanllmEmbeddingClient

`global/ai/BeanllmEmbeddingClient.java` — single active `EmbeddingClient` implementation.

```
POST {beanllm-url}/ai/embed
  Request: { text }
  Response: { embedding: List<Double>, dimensions: int }

Error: any exception → AiCallException(PROVIDER_ERROR, "embedding", ...)
```

No timeout configured (uses RestClient default) ⚠️ — large text inputs may hang indefinitely.

## AiStructuredExtractorImpl — Retry Logic

`AiStructuredExtractorImpl` (active when `provider=openai`) wraps `AiClient` with:
- Retry up to `max-retries` times per `AiFallbackPolicy.shouldRetry()`.
- On `INVALID_JSON`: appends stricter JSON-only instruction to system prompt on retry.
- On `RATE_LIMIT`: exponential backoff via `AiFallbackPolicy.retryDelayMs()`.
- Each attempt (success or failure) is persisted to `ai_call_history` via `AuditService` (never throws).
- After all retries exhausted: throws `DomainException(RESUME_ANALYSIS_FAILED)`.

## AiJsonParser

Strips markdown code fences (```json … ```) before parsing. Uses a permissive ObjectMapper copy (`FAIL_ON_UNKNOWN_PROPERTIES=false`) so new AI-response fields do not break existing schemas. Throws `AiCallException(INVALID_JSON)` on parse failure.

## AI Use Cases

- Resume structured extraction.
- GitHub evidence extraction.
- Job normalization.
- Match explanation.
- Advisor summary.
- Digest narrative generation (per job card).

## Rules

- AI never becomes the source of truth.
- AI output must be validated.
- AI claims must cite evidence where possible.
- Matching score is deterministic.
- Advisor can explain and prioritize but cannot invent facts.

## Model Routing (per use case)

| Use Case | Model size | Notes |
|---|---|---|
| Resume extraction | small/medium (gpt-4o-mini) | structured JSON, cheap |
| GitHub evidence extraction | small/medium | per-repo, high volume |
| Job normalization | small/medium | high volume, batch |
| Match explanation | small/medium | deterministic template preferred |
| Advisor summary | medium/large | context-rich, user-visible |
| Digest narrative | small/medium | `app.harness.model-map.generate-narrative` — per job card, high volume |
| Candidate embedding | text-embedding-3-small | 1536 dims |
| Job embedding | text-embedding-3-small | 1536 dims, stored in Job.embedding |
| Vision (README screenshots) | deferred Phase 2 | — |

Always use the smallest model that produces acceptable quality. Upgrade only when output quality is measurably insufficient.

## Embedding Pipeline

Job embeddings are generated automatically after each normalization (via `JobNormalizedEvent`).

```text
JobNormalizedEvent (AFTER_COMMIT)
  → JobEmbeddingEventListener (@Async)
    → JobEmbeddingServiceImpl.generateAndStore(jobId)
      → EmbeddingClient.embed(title + company + roleCategory + skills + description[:1000])
      → Job.updateEmbedding(vector)
      → JobRepository.save(job)
```

**EmbeddingClient** is provider-abstracted:
- `provider=openai` → `OpenAiEmbeddingClient` (POST /embeddings, model=`app.ai.model.embedding`)
- `provider=mock` or `provider=claude` → `StubEmbeddingClient` (returns zero vector, 1536 dims)

Embedding failures are swallowed and logged — a missing embedding means the job is excluded from vector search results but otherwise functions normally.

## Atlas Vector Search

Similar job search uses MongoDB Atlas `$vectorSearch` aggregation.

```text
GET /api/v1/jobs/{id}/similar?size=10
  → JobServiceImpl.findSimilarJobs(jobId, userId, limit)
    → JobEmbeddingService.findSimilar(jobId, limit)
      → JobRepository.findSimilarJobs(embedding, excludeJobId, limit)
        → $vectorSearch aggregation (index: job_embedding_idx, cosine similarity)
```

**Atlas index** — create once per environment:
```json
{
  "type": "vectorSearch",
  "fields": [{
    "type": "vector",
    "path": "embedding",
    "numDimensions": 1536,
    "similarity": "cosine"
  }]
}
```

On local MongoDB (without Atlas), `$vectorSearch` throws `MongoCommandException` which is caught and returns an empty list (graceful degradation). No code change needed between Atlas and local.

## AI Output Validation Pipeline

Every AI call must pass all 5 steps before the result is accepted:

```text
1. JSON parse           — raw response must be valid JSON, else INVALID_JSON
2. Schema validation    — must match declared response schema (required fields)
3. Confidence threshold — confidence < 0.3 → LOW_CONFIDENCE (flag, not discard)
4. Required fields      — non-nullable fields (title, skills) must not be null/empty
5. Taxonomy mapping     — skill names mapped to SkillTaxonomy aliases where possible
```

## Failure Type Taxonomy

| Failure type | Retry | Behavior |
|---|---|---|
| TIMEOUT | yes (max 2) | same prompt, longer timeout |
| RATE_LIMIT | yes (wait) | exponential backoff, up to provider reset time |
| INVALID_JSON | yes (1) | add stricter JSON-only instruction to retry prompt |
| SCHEMA_VALIDATION_FAILED | yes (1) | add schema violation detail to retry prompt |
| LOW_CONFIDENCE | no | accept result, flag for human review or fallback |
| PROVIDER_ERROR (5xx) | yes (2) | retry with backoff |

After max retries exhausted: throw `AiCallException` → service catches → use fallback path.

## Fallbacks

| Use Case | AI Failure Behavior |
|---|---|
| Resume analysis | mark analysis failed with reason |
| GitHub analysis | keep repo sync, mark analysis failed |
| Job normalization | mark job `NEEDS_REVIEW` |
| Match explanation | deterministic template |
| Advisor report | rule-based summary (`RuleBasedAdvisorFallback`) |
| Digest narrative | return original card with `narrative=null` (no exception propagation) |

## Prompt Style

All prompts must request JSON only and include:

- Schema.
- Unknown/null rule.
- Evidence requirement.
- No unsupported assumptions rule.

## GenerateNarrativeTool

`global/ai/harness/tool/GenerateNarrativeTool.java` — digest 파이프라인의 `AiEnrichDigestStep`에서 사용.

```text
Input:  candidateSummary (role + top 10 skills), jobDescription (원문 전체)
Output: 2-3 문장 plain text narrative (no markdown)
Model:  harnessProperties.modelFor("generate-narrative")
         → 설정 키: app.harness.model-map.generate-narrative

실패 처리:
  - AiCallException → FALLBACK = "This role matches your technical skills and experience profile." 반환
  - GenerateNarrativeTool 자체가 AiCallException을 삼킴
  - AiEnrichDigestStep.enrichCard()가 추가로 Exception을 catch → card 원본 반환 (narrative=null)
```

⚠️ **비용 주의**: 이 Tool은 digest 실행당 `후보자 수 × TOP_N` 회 호출된다. 1,000명 × 5 = 5,000 AI calls/일.

## Wiki Update Rule

If a prompt changes, update this page or the relevant domain page in the same commit.

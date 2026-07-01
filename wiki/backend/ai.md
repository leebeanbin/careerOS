# AI Usage

CareerOS uses AI through a wiki-documented, provider-abstracted, fallback-safe design.

This is the Karpathy-style rule for this project: prompts, assumptions, examples, failure modes, and model routing live here so future agents do not rediscover them from code.

## Provider Configuration

```yaml
app:
  ai:
    provider: ${AI_PROVIDER:openai}      # openai (or any non-mock value) | mock
    beanllm-url: ${BEANLLM_URL:http://localhost:8002}
    model:
      extraction: ${AI_MODEL_EXTRACTION:gpt-4o-mini}   # or airllm/mistral-7b for local
      advisor: ${AI_MODEL_ADVISOR:gpt-4o}
      embedding: text-embedding-3-small
      vision: gpt-4o
    timeout-seconds: 30
    local-timeout-seconds: ${AI_LOCAL_TIMEOUT:120}     # AirLLM layer-loading overhead
    max-retries: 2
```

`provider != mock` — activates `BeanllmAiClient` and `BeanllmEmbeddingClient`.  
Both connect to the internal **beanllm** proxy service at `app.ai.beanllm-url`.  
- `BeanllmAiClient` → `POST /ai/complete` (text generation)
- `BeanllmEmbeddingClient` → `POST /ai/embed` (vector embedding)

`provider=mock` — `BeanllmAiClient` and `BeanllmEmbeddingClient` are not registered.  
`StubAiStructuredExtractor` (always returns hardcoded stub data) and `StubEmbeddingClient` (returns zero vector) take over.  
Used in all test profiles (`application-test.yml`).

---

## BeanllmAiClient

`global/ai/BeanllmAiClient.java` — single active `AiClient` implementation.

```
POST {beanllm-url}/ai/complete
  Request: { model, system, content, image_base64 }
  Response: { content, tokens_used }
```

**Timeout behavior:**
- Default models → `timeout-seconds` (30s)
- Models with `airllm/` prefix → `local-timeout-seconds` (120s default)

Two separate `RestClient` instances handle the split — no per-request overhead.

```
Error mapping:
  HTTP 429 → AiCallException(RATE_LIMIT)
  HTTP 4xx → AiCallException(PROVIDER_ERROR)
  HTTP 5xx → AiCallException(PROVIDER_ERROR)
  ResourceAccessException → AiCallException(TIMEOUT)
  JSON parse failure → AiCallException(INVALID_JSON)
```

---

## 로컬 LLM — Ollama via beanllm

beanllm의 로컬 LLM 백엔드는 **Ollama**. 설치된 모델은 beanllm이 Ollama daemon에 질의해 확인한다.

### CareerOS 설정

```bash
AI_MODEL_EXTRACTION=phi3:latest   # Ollama에 설치된 모델 이름 그대로
AI_LOCAL_TIMEOUT=120              # 첫 실행 시 모델 로딩 여유
```

`BeanllmAiClient`는 모델 이름이 `airllm/` prefix를 가지면 `local-timeout-seconds`(120s)를 사용한다.  
그 외 모든 모델(Ollama 포함)은 `timeout-seconds`(30s)를 사용한다.

### 모델 디스커버리

`GET /api/v1/admin/ai/models` — beanllm에서 설치된 Ollama 모델을 조회하고 use case별 추천을 반환.

```json
{
  "beanllmReachable": true,
  "installedLocalModels": ["phi3:latest", "llama3:8b", "nomic-embed-text"],
  "availableCloudProviders": ["openai"],
  "recommendations": [
    { "useCase": "extraction", "recommendedModel": "phi3:latest", "source": "local", "reason": "...", "alternatives": ["llama3:8b"] },
    { "useCase": "advisor",    "recommendedModel": "gpt-4o",      "source": "cloud", "reason": "No large local model" },
    { "useCase": "embedding",  "recommendedModel": "nomic-embed-text", "source": "local", "reason": "Local embedding, no API cost" }
  ],
  "currentConfig": { "extraction": "gpt-4o-mini", "advisor": "gpt-4o", "embedding": "text-embedding-3-small", "vision": "gpt-4o" }
}
```

beanllm 엔드포인트: `GET /api/config/models` — active provider별 모델 목록 (Ollama는 실제 설치된 모델만 포함).

추천 우선순위:

| use case | 로컬 우선 순위 | 클라우드 fallback |
|---|---|---|
| extraction | phi3 > qwen2.5 > mistral > llama3:8b | gpt-4o-mini |
| advisor | llama3:70b > mixtral > qwen2.5:72b | gpt-4o |
| vision | qwen2vl > llava > moondream | gpt-4o |
| embedding | nomic-embed-text > mxbai-embed > bge-m3 | text-embedding-3-small |

---

## BeanllmEmbeddingClient

`global/ai/BeanllmEmbeddingClient.java` — single active `EmbeddingClient` implementation.

```
POST {beanllm-url}/ai/embed
  Request: { text }
  Response: { embedding: List<Double>, dimensions: int }

Error: any exception → AiCallException(PROVIDER_ERROR, "embedding", ...)
```

No timeout configured (uses RestClient default) ⚠️ — large text inputs may hang indefinitely.

---

## OCR Integration (unlimited-ocr via beanllm)

이미지 기반 PDF(스캔본)에서 텍스트 추출 시 OCR이 필요하다.  
기존 Tesseract/AWS Textract 대신 beanllm이 unlimited-ocr을 래핑해 제공한다.

### CareerOS 설정

```yaml
app:
  resume:
    ocr:
      provider: ${OCR_PROVIDER:beanllm}   # beanllm | tesseract | textract
      language: ${OCR_LANGUAGE:kor+eng}
```

`beanllm`이 기본값이다. Tesseract/Textract는 fallback으로 보존되어 있으며 환경변수로 전환 가능하다.

### beanllm OCR 엔드포인트 계약

beanllm OCR는 **이미지 파일** 업로드 방식. PDF는 CareerOS에서 PDFBox로 페이지별 PNG로 렌더링 후 전송.

```
POST /api/ocr/recognize?engine=paddleocr&language=auto
Content-Type: multipart/form-data

Request: file (image/png — 200 DPI PNG of one PDF page)

Response:
{
  "text": "추출된 텍스트...",
  "confidence": 0.95,
  "word_count": 250
}
```

PDF 한 페이지 = 한 번의 HTTP 요청. `OcrTextExtractor.extractWithBeanllm()`이 페이지 순서대로 concatenate.  
개별 페이지 실패는 warn 로그만 남기고 empty 처리 (다음 페이지 계속).

### OcrTextExtractor provider 전환

| `OCR_PROVIDER` | 동작 |
|---|---|
| `beanllm` (기본) | PDF→PNG per page → `/api/ocr/recognize` |
| `tesseract` | 로컬 Tesseract binary (tess4j) |
| `textract` | AWS Textract SDK |

---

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
- OCR text extraction (via beanllm unlimited-ocr).

## Rules

- AI never becomes the source of truth.
- AI output must be validated.
- AI claims must cite evidence where possible.
- Matching score is deterministic.
- Advisor can explain and prioritize but cannot invent facts.

## Model Routing (per use case)

| Use Case | Model 설정 키 | Default | 로컬 대체 |
|---|---|---|---|
| Resume extraction | `AI_MODEL_EXTRACTION` | gpt-4o-mini | airllm/mistral-7b |
| GitHub evidence extraction | `AI_MODEL_GITHUB` | gpt-4o-mini | airllm/phi-3-mini |
| Job normalization | `AI_MODEL_EXTRACTION` | gpt-4o-mini | airllm/mistral-7b |
| Match explanation | `AI_MODEL_ADVISOR` | gpt-4o | — (품질 중요) |
| Advisor summary | `AI_MODEL_ADVISOR` | gpt-4o | — (품질 중요) |
| Digest narrative | `AI_MODEL_NARRATIVE` | gpt-4o | airllm/mistral-7b |
| Candidate embedding | fixed | text-embedding-3-small | — |
| Job embedding | fixed | text-embedding-3-small | — |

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
| OCR extraction | return empty string, warn log — analysis proceeds with empty text |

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

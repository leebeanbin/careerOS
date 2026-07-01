# AI Usage

CareerOS uses AI through a wiki-documented, provider-abstracted, fallback-safe design.

This is the Karpathy-style rule for this project: prompts, assumptions, examples, failure modes, and model routing live here so future agents do not rediscover them from code.

## Provider Configuration

```yaml
app:
  ai:
    provider: ${AI_PROVIDER:openai}            # openai (or any non-mock value) | mock
    beanllm-url: ${BEANLLM_URL:http://localhost:8002}   # beanllm playground runs on 8000 by default; set env accordingly
    model:
      extraction: ${AI_MODEL_EXTRACTION:gpt-4o-mini}
      advisor: ${AI_MODEL_ADVISOR:gpt-4o}
      embedding: text-embedding-3-small
      vision: gpt-4o
    timeout-seconds: 30
    local-timeout-seconds: ${AI_LOCAL_TIMEOUT:120}      # first-run Ollama model loading overhead
    auto-select-local: ${AI_AUTO_SELECT_LOCAL:false}    # true → apply local model recommendations at startup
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

beanllm의 로컬 LLM 백엔드는 **Ollama**. 설치된 모델은 beanllm이 Ollama daemon에 질의해 실제 설치 여부를 확인한다.

### 로컬 모델 추가 방법

```bash
# Ollama로 모델 pull (beanllm playground가 자동으로 인식)
ollama pull phi3:latest
ollama pull llama3:8b
ollama pull nomic-embed-text   # 로컬 임베딩용

# 현재 설치된 모델 확인
ollama list
```

beanllm playground UI에서 `POST /api/models/{model_name}/pull` API로 다운로드도 가능.

### 지원 로컬 모델 목록

| 모델 | Ollama pull 이름 | 용도 | VRAM | 비고 |
|---|---|---|---|---|
| **Phi-3 Mini** | `phi3:latest` / `phi3:mini` | extraction, 빠른 요약 | ~2GB | 경량, 한국어 약간 약함 |
| **Phi-3 Medium** | `phi3:medium` | extraction, 고품질 | ~8GB | 한국어 개선 |
| **Qwen2.5 7B** | `qwen2.5:7b` | extraction, 한국어 강 | ~5GB | 한국어 문서 최적 |
| **Qwen2.5 72B** | `qwen2.5:72b` | advisor, 고품질 추론 | ~42GB | 대형 모델 |
| **Mistral 7B** | `mistral:7b` | extraction, 일반 추론 | ~4GB | 영어 중심 |
| **Llama3 8B** | `llama3:8b` | 범용 extraction | ~5GB | Meta 오픈 모델 |
| **Llama3 70B** | `llama3:70b` | advisor, 장문 분석 | ~42GB | 고품질 추론 |
| **Llama3.3 70B** | `llama3.3:70b` | advisor, 최신 | ~42GB | 2024년 최신 |
| **Mixtral 8x7B** | `mixtral:8x7b` | advisor, MoE | ~26GB | 고속 대형 추론 |
| **Qwen2-VL** | `qwen2vl:7b` | vision (이력서 레이아웃) | ~5GB | 멀티모달 |
| **LLaVA** | `llava:7b` | vision | ~4GB | 이미지 이해 |
| **nomic-embed-text** | `nomic-embed-text` | 임베딩 | ~270MB | 로컬 벡터 생성 |
| **mxbai-embed** | `mxbai-embed-large` | 임베딩, 고품질 | ~670MB | 768차원 |
| **bge-m3** | `bge-m3` | 임베딩, 다국어 | ~570MB | 한국어 포함 |

> **한국어 이력서 추출 최적 선택**: `qwen2.5:7b` — 한국어 이해 우수, VRAM 5GB.
> **비용 0 운영**: extraction=`phi3:latest`, embedding=`nomic-embed-text`, advisor는 cloud fallback.

### 모델 디스커버리 API

`GET /api/v1/admin/ai/models` — 읽기 전용. 설치된 모델 + use case별 추천 반환.

```json
{
  "beanllmReachable": true,
  "installedLocalModels": ["phi3:latest", "llama3:8b", "nomic-embed-text"],
  "availableCloudProviders": ["openai"],
  "recommendations": [
    { "useCase": "extraction", "recommendedModel": "phi3:latest", "source": "local",
      "reason": "Small local model, fast structured JSON output", "alternatives": ["llama3:8b"] },
    { "useCase": "advisor",    "recommendedModel": "gpt-4o",      "source": "cloud",
      "reason": "No large local model (70b+) installed" },
    { "useCase": "embedding",  "recommendedModel": "nomic-embed-text", "source": "local",
      "reason": "Local embedding model — no API cost", "alternatives": [] }
  ],
  "currentConfig": {
    "extraction": "gpt-4o-mini", "advisor": "gpt-4o",
    "embedding": "text-embedding-3-small", "vision": "gpt-4o"
  }
}
```

beanllm 호출: `GET /api/config/models` — Ollama는 실제 설치된 모델만 포함.

추천 우선순위:

| use case | 로컬 우선 순위 | 클라우드 fallback |
|---|---|---|
| extraction | phi3 > qwen2.5 > mistral > llama3:8b | gpt-4o-mini |
| advisor | llama3:70b > llama3.3:70b > mixtral > qwen2.5:72b | gpt-4o |
| vision | qwen2vl > llava > bakllava > moondream | gpt-4o |
| embedding | nomic-embed-text > mxbai-embed > all-minilm > bge-m3 | text-embedding-3-small |

### Auto-Routing (Phase 2)

**시작 시 자동 적용 (`auto-select-local=true`)**

```bash
AI_AUTO_SELECT_LOCAL=true   # beanllm 기동 시 로컬 모델이 있으면 자동 적용
```

`ApplicationReadyEvent` 시점에 `LocalModelAutoRouter`가 beanllm에 질의하고,  
`source=local`인 추천을 `AiProviderProperties.ModelConfig`에 즉시 반영한다.  
beanllm 미응답이면 기존 config 유지 (silent skip).

**수동 트리거 (런타임 적용)**

```bash
# 서버 재시작 없이 로컬 모델로 전환
curl -X POST http://localhost:8080/api/v1/admin/ai/models/apply

# 응답: { "data": { "extraction": "phi3:latest", "vision": "qwen2vl:7b" } }
# 빈 data = beanllm 미응답 또는 설치된 로컬 모델 없음
```

`POST /api/v1/admin/ai/models/apply`는 `source=local`인 use case만 덮어쓴다.  
`source=cloud`인 추천(로컬 모델 없음)은 현재 config를 그대로 유지한다.

> **embedding 제외**: `BeanllmEmbeddingClient`가 모델 이름을 per-request로 전달하지 않아  
> auto-routing이 embedding use case를 변경해도 실제 효과가 없다.  
> 로컬 임베딩은 beanllm 자체 설정에서 기본 임베딩 모델을 변경해야 한다.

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

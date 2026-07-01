# AI Usage

CareerOS uses AI through a wiki-documented, provider-abstracted, fallback-safe design.

This is the Karpathy-style rule for this project: prompts, assumptions, examples, failure modes, and model routing live here so future agents do not rediscover them from code.

## Provider Configuration

```yaml
app:
  ai:
    provider: ${AI_PROVIDER:openai}            # openai (or any non-mock value) | mock
    beanllm-url: ${BEANLLM_URL:http://localhost:8002}
    model:
      extraction: ${AI_MODEL_EXTRACTION:gpt-4o-mini}
      advisor: ${AI_MODEL_ADVISOR:gpt-4o}
      embedding: ${AI_MODEL_EMBEDDING:text-embedding-3-small}
      vision: ${AI_MODEL_VISION:gpt-4o}
    timeout-seconds: 30
    local-timeout-seconds: ${AI_LOCAL_TIMEOUT:120}
    auto-select-local: ${AI_AUTO_SELECT_LOCAL:false}
    mode: ${AI_MODE:balanced}                  # lite | balanced | full
    max-retries: 2
```

`provider != mock` — activates `BeanllmAiClient` and `BeanllmEmbeddingClient`.
Both connect to the internal **beanllm** proxy at `app.ai.beanllm-url`.

`provider=mock` — `StubAiStructuredExtractor` (hardcoded stub) and `StubEmbeddingClient` (zero vector) take over.
Used in all test profiles (`application-test.yml`).

---

## BeanllmAiClient

`global/ai/BeanllmAiClient.java`

```
POST {beanllm-url}/ai/complete
  Request: { model, system, content, image_base64? }
  Response: { content, tokens_used }
```

**Timeout behavior:**
- Default models → `timeout-seconds` (30s)
- `airllm/` prefix → `local-timeout-seconds` (120s) — two separate RestClient instances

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

### 지원 로컬 모델 목록 (2026-07 기준)

#### Extraction (구조화 JSON 추출)

| 모델 | pull 이름 | VRAM | 한국어 | 비고 |
|---|---|---|---|---|
| **Qwen3 7B** ⭐ | `qwen3:7b` | ~6GB | ✅ | 네이티브 JSON schema, 한국어 1순위 |
| **Qwen3 14B** | `qwen3:14b` | ~9GB | ✅ | VRAM 여유 시 품질 향상 |
| **Gemma3 12B** | `gemma3:12b` | ~8GB | ✅ 140개 언어 | Google 멀티모달 |
| **Phi-4 14B** | `phi4:14b` | ~9GB | △ | Microsoft, 추론 강함 |
| **Qwen2.5 7B** | `qwen2.5:7b` | ~5GB | ✅ | Qwen3 없을 때 유효 |

#### Advisor (장문 추론, 고품질)

| 모델 | pull 이름 | VRAM | 비고 |
|---|---|---|---|
| **Qwen3 32B** ⭐ | `qwen3:32b` | ~20GB Q4 | 2026-07 1순위 — HumanEval 92%, thinking 모드 지원, JSON schema |
| **DeepSeek-R1 32B** | `deepseek-r1:32b` | ~20GB Q4 | 강한 CoT 추론, Qwen3 없을 때 |
| **DeepSeek-R1 14B** | `deepseek-r1:14b` | ~9GB | 12GB GPU 옵션 |
| **Llama3.3 70B** | `llama3.3:70b` | ~42GB | 듀얼 GPU 또는 Mac 64GB |
| **Mixtral 8x7B** | `mixtral:8x7b` | ~26GB | MoE, 속도·품질 균형 |

#### Vision / 문서 OCR (VLM 기반)

| 모델 | pull 이름 | VRAM | 비고 |
|---|---|---|---|
| **Qwen3-VL 8B** ⭐ | `qwen3-vl:8b` | ~6GB | 2026-07 1순위 — 32개 언어 OCR, blur/기울기 강화 |
| **Qwen2.5-VL 7B** | `qwen2.5vl:7b` | ~5GB | Qwen3-VL 없을 때 |
| **Gemma3 12B** | `gemma3:12b` | ~8GB | 140개 언어 멀티모달 |
| **Llama3.2-Vision 11B** | `llama3.2-vision:11b` | ~8GB | Meta vision |

#### Embedding

| 모델 | pull 이름 | VRAM | MTEB | 비고 |
|---|---|---|---|---|
| **Qwen3-Embedding 8B** ⭐ | `qwen3-embedding:8b` | ~5GB Q4 | **70.58** 다국어 1위 | text-embedding-3-large 초과 |
| **bge-m3** | `bge-m3` | ~570MB | 62~65 | 100+ 언어, 경량 |
| **Jina Embeddings v3** | `jina-embeddings-v3` | ~700MB | ~65 | 경량 |

#### 전용 OCR 모델

| 모델 | pull 이름 | VRAM | OmniDocBench | 한국어 | 비고 |
|---|---|---|---|---|---|
| **GLM-OCR** ⭐ | `glm-ocr` | ~2GB | **94.62 #1** | ✅ 공식 지원 | 0.9B 초경량, Gemini/GPT 초과 |
| **DeepSeek-OCR** | `deepseek-ocr` | ~7GB | 미발표 | ❓ | 마크다운 출력 강점 |
| **Unlimited-OCR** | HF only | ~4GB | ~93% | ❓ | Baidu, 멀티페이지 특화, Ollama 미지원 |

> `unlimited-ocr`는 beanllm이 `baidu/Unlimited-OCR` (HuggingFace)를 로드해 제공. Ollama 직접 실행 불가.

---

### 모드 — 로컬 모델 부하 조절

리소스 부담에 따라 `AI_MODE`로 auto-routing 범위를 제어한다.

| 모드 | 로컬 대상 use cases | 필요 VRAM | 용도 |
|---|---|---|---|
| `lite` | extraction | ~6GB | 저사양 환경, 최소 로컬 |
| `balanced` *(기본)* | extraction + vision | ~12GB | 일반 개발 환경 |
| `full` | extraction + advisor + vision | ~32GB | 고사양 GPU |

> embedding은 모든 모드에서 제외 — `BeanllmEmbeddingClient`가 per-request 모델 이름을 전달하지 않음.  
> OCR provider는 `OCR_PROVIDER` 환경변수로 별도 제어.

```bash
# 예시: balanced 모드로 시작 시 자동 적용
AI_AUTO_SELECT_LOCAL=true AI_MODE=balanced ./gradlew bootRun

# 런타임 변경 (서버 재시작 없이)
curl -X POST "http://localhost:8080/api/v1/admin/ai/models/apply"
```

---

### 모델 디스커버리 & 관리 API

| 엔드포인트 | 설명 |
|---|---|
| `GET /api/v1/admin/ai/models` | 설치된 모델 + use case별 추천 (read-only) |
| `POST /api/v1/admin/ai/models/apply` | 현재 모드 scope의 로컬 추천 즉시 적용 |
| `POST /api/v1/admin/ai/models/pull?model=glm-ocr` | Ollama 모델 다운로드 (완료까지 blocking) |
| `DELETE /api/v1/admin/ai/models/{modelName}` | Ollama 모델 삭제 (저장공간 확보) |

`GET /api/v1/admin/ai/models` 응답 예시:

```json
{
  "beanllmReachable": true,
  "installedLocalModels": ["qwen3:7b", "qwen3-embedding:8b", "qwen3:32b", "qwen3-vl:8b", "glm-ocr"],
  "recommendations": [
    { "useCase": "extraction", "recommendedModel": "qwen3:7b",          "source": "local" },
    { "useCase": "advisor",    "recommendedModel": "qwen3:32b",          "source": "local" },
    { "useCase": "vision",     "recommendedModel": "qwen3-vl:8b",        "source": "local" },
    { "useCase": "embedding",  "recommendedModel": "qwen3-embedding:8b", "source": "local" },
    { "useCase": "ocr",        "recommendedModel": "glm-ocr",            "source": "local" }
  ]
}
```

추천 우선순위 (2026-07):

| use case | 로컬 우선 순위 | 클라우드 fallback |
|---|---|---|
| extraction | qwen3:7b > qwen3:14b > gemma3:12b > phi4 > qwen2.5:7b > mistral | gpt-4o-mini |
| advisor | **qwen3:32b** > deepseek-r1:32b > deepseek-r1:14b > llama3.3:70b > mixtral | gpt-4o |
| vision | **qwen3-vl** > qwen2.5vl > gemma3 > llama3.2-vision | gpt-4o |
| embedding | qwen3-embedding:8b > bge-m3 > jina-embeddings-v3 > mxbai-embed | text-embedding-3-small |
| ocr | **glm-ocr** > deepseek-ocr | (없음 — beanllm-paddleocr로 fallback) |

### Auto-Routing

`app.ai.auto-select-local=true` 설정 시 `ApplicationReadyEvent`에서 자동 실행.
beanllm 미응답이면 silent skip (기존 config 유지).

---

## OCR Integration

이미지 기반 PDF에서 텍스트 추출. `OcrTextExtractor`가 provider에 따라 라우팅한다.

### 설정

```yaml
app:
  resume:
    ocr:
      provider: ${OCR_PROVIDER:beanllm}   # glm-ocr | unlimited-ocr | beanllm | tesseract | textract
      language: ${OCR_LANGUAGE:kor+eng}
```

### Provider별 동작

| `OCR_PROVIDER` | 엔드포인트 | 방식 | 비고 |
|---|---|---|---|
| `glm-ocr` | `POST /ai/ocr/glm` | 페이지별 PNG multipart → Ollama glm-ocr | OmniDocBench #1, 한국어 ✅ |
| `unlimited-ocr` | `POST /ai/ocr/unlimited` | PDF base64 전송 → Baidu unlimited-ocr | 멀티페이지 특화, lazy load |
| `beanllm` *(기본)* | `POST /api/ocr/recognize` | 페이지별 PNG → PaddleOCR | 안정적 fallback |
| `tesseract` | — | 로컬 Tesseract binary (tess4j) | |
| `textract` | — | AWS Textract SDK | |

**glm-ocr / beanllm(PaddleOCR) 흐름:**
```
PDF → PDFBox(200 DPI) → PNG per page → POST beanllm → text per page → concatenate
```

**unlimited-ocr 흐름:**
```
PDF bytes → base64 → POST beanllm /ai/ocr/unlimited → unlimited-ocr(HF) → text
```

개별 페이지 실패는 warn 로그만 남기고 empty 처리 (다음 페이지 계속).

---

## BeanllmEmbeddingClient

`global/ai/BeanllmEmbeddingClient.java`

```
POST {beanllm-url}/ai/embed
  Request: { text }
  Response: { embedding: List<Double>, dimensions: int }

Priority: Ollama (qwen3-embedding:8b) → OpenAI (text-embedding-3-small)
Error: any exception → AiCallException(PROVIDER_ERROR, "embedding")
```

---

## AiStructuredExtractorImpl — Retry Logic

`AiStructuredExtractorImpl` wraps `AiClient` with:
- Retry up to `max-retries` times per `AiFallbackPolicy.shouldRetry()`.
- On `INVALID_JSON`: appends stricter JSON-only instruction to retry.
- On `RATE_LIMIT`: exponential backoff.
- Each attempt persisted to `ai_call_history` via `AuditService`.
- After all retries: throws `DomainException(RESUME_ANALYSIS_FAILED)`.

## AiJsonParser

Strips markdown code fences before parsing. Uses permissive ObjectMapper (`FAIL_ON_UNKNOWN_PROPERTIES=false`). Throws `AiCallException(INVALID_JSON)` on failure.

## AI Use Cases

- Resume structured extraction
- GitHub evidence extraction
- Job normalization
- Match explanation
- Advisor summary
- Digest narrative generation
- OCR text extraction (glm-ocr / unlimited-ocr / PaddleOCR via beanllm)

## Model Routing (per use case)

| Use Case | 설정 키 | Default | 로컬 대체 |
|---|---|---|---|
| Resume extraction | `AI_MODEL_EXTRACTION` | gpt-4o-mini | qwen3:7b |
| Job normalization | `AI_MODEL_EXTRACTION` | gpt-4o-mini | qwen3:7b |
| Match explanation | `AI_MODEL_ADVISOR` | gpt-4o | qwen3:32b |
| Advisor summary | `AI_MODEL_ADVISOR` | gpt-4o | qwen3:32b |
| GitHub evidence | `AI_MODEL_EXTRACTION` | gpt-4o-mini | qwen3:7b |
| Digest narrative | `AI_MODEL_ADVISOR` | gpt-4o | qwen3:7b |
| Embedding | `AI_MODEL_EMBEDDING` | text-embedding-3-small | qwen3-embedding:8b |
| Vision/OCR (VLM) | `AI_MODEL_VISION` | gpt-4o | qwen3-vl:8b |

## Embedding Pipeline

```text
JobNormalizedEvent (AFTER_COMMIT)
  → JobEmbeddingEventListener (@Async)
    → JobEmbeddingServiceImpl.generateAndStore(jobId)
      → EmbeddingClient.embed(title + company + roleCategory + skills + description[:1000])
      → Job.updateEmbedding(vector)
```

Embedding failures are swallowed and logged — job is excluded from vector search but otherwise functions normally.

## Atlas Vector Search

```text
GET /api/v1/jobs/{id}/similar?size=10
  → $vectorSearch (index: job_embedding_idx, cosine similarity)
```

On local MongoDB (without Atlas), `$vectorSearch` returns empty list gracefully.

## AI Output Validation Pipeline

```text
1. JSON parse           — raw response must be valid JSON
2. Schema validation    — must match declared response schema
3. Confidence threshold — confidence < 0.3 → LOW_CONFIDENCE (flag, not discard)
4. Required fields      — non-nullable fields must not be null/empty
5. Taxonomy mapping     — skill names mapped to SkillTaxonomy aliases
```

## Failure Type Taxonomy

| Failure type | Retry | Behavior |
|---|---|---|
| TIMEOUT | yes (max 2) | same prompt |
| RATE_LIMIT | yes | exponential backoff |
| INVALID_JSON | yes (1) | add stricter JSON instruction |
| SCHEMA_VALIDATION_FAILED | yes (1) | add schema violation detail |
| LOW_CONFIDENCE | no | accept, flag for review |
| PROVIDER_ERROR (5xx) | yes (2) | retry with backoff |

## Fallbacks

| Use Case | AI Failure Behavior |
|---|---|
| Resume analysis | mark FAILED |
| GitHub analysis | keep sync, mark FAILED |
| Job normalization | mark NEEDS_REVIEW |
| Match explanation | deterministic template |
| Advisor report | RuleBasedAdvisorFallback |
| Digest narrative | return card with narrative=null |
| OCR extraction | return empty string, warn log |

## Prompt Style

All prompts must request JSON only and include: schema, unknown/null rule, evidence requirement, no unsupported assumptions rule.

## GenerateNarrativeTool

`global/ai/harness/tool/GenerateNarrativeTool.java`

```text
Input:  candidateSummary, jobDescription
Output: 2-3 문장 plain text narrative
Model:  app.harness.model-map.generate-narrative

실패: AiCallException → FALLBACK 문자열 반환 (삼킴)
```

⚠️ **비용 주의**: digest 실행당 `후보자 수 × TOP_N` 회 호출 (1,000명 × 5 = 5,000 calls/일).

## Wiki Update Rule

If a prompt changes, update this page or the relevant domain page in the same commit.

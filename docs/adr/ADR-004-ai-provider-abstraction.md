# ADR-004: AI Provider Abstraction (via beanllm proxy)

🌐 **English** | [한국어](./ADR-004-ai-provider-abstraction.ko.md)

* **Status:** Accepted
* **Date:** 2025-11
* **Author(s):** leebeanbin

---

## Context & Problem Statement

CareerOS uses AI in more than 6 use cases (resume analysis, job posting normalization, match explanation, advisor report, Digest narrative, etc.). Each use case has a different optimal model (cost vs. quality), and there is a high likelihood of replacing or combining model providers in the long term.

Additionally, calling the OpenAI API directly from all domain services scatters API key management, request logging, and cost tracking.

---

## Decision Drivers

* Minimize domain code changes when replacing models.
* Enable running unit tests without actual AI calls in test environments.
* Centralize API key management and request logging.
* Select different model sizes per use case (cost optimization).

---

## Considered Options

1. **Direct OpenAI SDK Calls** — Call the API directly from each service.
2. **Spring AI** — Spring's official AI abstraction layer.
3. **AiClient Interface + beanllm Proxy** ← Selected

---

## Decision Outcome

Chosen Option: **Option 3**.

We define an `AiClient` interface, with the actual implementation routed through **beanllm** (an internal AI proxy server).
In test environments, `StubAiStructuredExtractor` returns hardcoded mock results.

```
global/ai/
  AiClient              ← Interface (call, callWithImage)
  EmbeddingClient       ← Interface (embed)
  BeanllmAiClient       ← Real Implementation (provider != mock)
  BeanllmEmbeddingClient ← Real Implementation
  StubAiStructuredExtractor ← Mock (provider = mock, for testing)
  StubEmbeddingClient   ← Mock (provider = mock)
```

**provider configuration:**
```yaml
app.ai.provider: openai   # Enables BeanllmAiClient
app.ai.provider: mock     # Enables StubAiStructuredExtractor
```

**beanllm communication:**
```
POST {beanllm-url}/ai/complete
  Request:  { model, system, content, image_base64? }
  Response: { content, tokens_used }

POST {beanllm-url}/ai/embed
  Request:  { text }
  Response: { embedding: List<Double>, dimensions: int }
```

**Model Routing by Use Case:**
```yaml
app.ai.model:
  extraction: gpt-4o-mini   # Resume/job extraction (high volume, low cost)
  advisor: gpt-4o           # AI Advisor (requires high quality)
  embedding: text-embedding-3-small
app.harness.model-map:
  generate-narrative: gpt-4o  # Digest narrative
```

### Consequences

* **Positive:**
  - Domain services depend only on the `AiClient` interface → swap models by changing implementation.
  - Switch to `provider: mock` to run all tests without actual AI calls.
  - Centralize request logging, cost tracking, and rate limiting in beanllm.
  - Adjust model sizes per use case via configuration files.
* **Negative/Trade-offs:**
  - beanllm is a single point of failure (SPOF) — if it goes down, all AI functionality fails.
  - No timeouts set on `EmbeddingClient` in beanllm (uses defaults, needs improvement).
  - An additional network hop is introduced (CareerOS -> beanllm -> OpenAI).

---

## Options Comparison Matrix

| Criteria | Direct OpenAI SDK | Spring AI | AiClient + beanllm |
|---|---|---|---|
| **Ease of Model Change** | ❌ Code Change | ✅ | ✅ Config Change Only |
| **Test Isolation** | ❌ Mock Required | ✅ | ✅ provider=mock |
| **API Key Centralization** | ❌ Dispersed | ✅ | ✅ beanllm Centralized |
| **Spring Dependency** | Low | High | Low |
| **Extra Server Required** | ❌ | ❌ | ✅ beanllm |

---

[◀ Previous](ADR-003-redis-queue-worker.md) | [Main Index](../../README.md) | [Next ▶](ADR-005-spring-application-event.md)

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

Define the `AiClient` interface, with the actual implementation routing requests through **beanllm** (an internal AI proxy server).

> [!TIP]
> **Testing Isolation Design**: Setting `app.ai.provider: mock` runs all 400+ unit and integration tests offline without paying for AI tokens or experiencing network latency.

In testing environments, `StubAiStructuredExtractor` returns hardcoded mock results.

```
global/ai/
  AiClient              ← Interface (call, callWithImage)
  EmbeddingClient       ← Interface (embed)
  BeanllmAiClient       ← Actual implementation (provider != mock)
  BeanllmEmbeddingClient ← Actual implementation
  StubAiStructuredExtractor ← Mock (provider = mock, for tests)
  StubEmbeddingClient   ← Mock (provider = mock)
```

**provider Configuration:**
```yaml
app.ai.provider: openai   # Activates BeanllmAiClient
app.ai.provider: mock     # Activates StubAiStructuredExtractor
```

**beanllm Communication:**
```
POST {beanllm-url}/ai/complete
  Request:  { model, system, content, image_base64? }
  Response: { content, tokens_used }

POST {beanllm-url}/ai/embed
  Request:  { text }
  Response: { embedding: List<Double>, dimensions: int }
```

**Model Routing by Use-case:**
```yaml
app.ai.model:
  extraction: gpt-4o-mini   # Resume/Job extraction (High frequency, low cost)
  advisor: gpt-4o           # Advisor (Needs high quality)
  embedding: text-embedding-3-small
app.harness.model-map:
  generate-narrative: gpt-4o  # Digest narrative
```

### Consequences

* **Positive:**
  - Domain services depend only on `AiClient` interface → implementations can be swapped without touching domain code.
  - Switching to `provider: mock` runs the test suite fully offline.
  - Request logging, cost tracking, and rate limits are centralized in beanllm.
  - Model sizes can be adjusted per use-case in configuration files.
* **Negative/Trade-offs:**
  - beanllm is a Single Point of Failure (SPOF) — if it goes down, all AI functionality is unavailable.
  - beanllm timeout is not configured in `EmbeddingClient` (uses defaults, needs improvement).
  - Introduces one additional network hop (CareerOS → beanllm → OpenAI).

> [!WARNING]
> **Additional Network Hop and Outage Propagation**: Since beanllm acts as a proxy, any outage in beanllm freezes all AI operations in the backend. To mitigate this risk, `AiFallbackPolicy` and rule-based fallbacks are implemented in domain services.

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

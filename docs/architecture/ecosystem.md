# CareerOS Ecosystem Architecture

🌐 **English** | [한국어](./ecosystem.ko.md)

Three separate repositories make up the unified Career AI Platform:

| Project | Role | Language / Framework | Tests |
|---------|------|-----------------|--------|
| **[beanllm](https://github.com/leebeanbin/beanllm)** | AI Infrastructure — Unified client for 8 LLM providers (PyPI library) | Python · Clean Architecture | [6,454 passed · 124 skipped · 80% coverage](https://github.com/leebeanbin/beanllm/actions/runs/51633314760/job/159597736436) |
| **[careerOS](https://github.com/leebeanbin/careerOS)** | Career AI Platform Backend Hub | Spring Boot 3.3 · 14 domains | 543 `@Test` methods · [536 passed in CI](https://github.com/leebeanbin/careerOS/actions/runs/51710601007) |
| **[dinobot](https://github.com/leebeanbin/dinobot)** | Discord Career Bot — Onboarding & daily digest dispatcher | Python · FastAPI · Discord.py | — |

---

## System Connection Diagram

```mermaid
graph TB
    subgraph beanllm ["🧠 beanllm (Python · PyPI)"]
        BL["Unified LLM Client\n8 providers\nClean Architecture"]
    end

    subgraph careeros ["🚀 careerOS (Spring Boot 3.3)"]
        direction TB
        AIC["AiClient / EmbeddingClient\nInterface"]
        BC["BeanllmAiClient\nBeanllmEmbeddingClient"]
        DOM["14 Domains\nresume · job · match\nadvisor · candidate · …"]
        NCR["NotificationChannelRouter\nDiscordWebhookChannel"]
        AIC --> BC
        DOM --> AIC
        DOM --> NCR
    end

    subgraph dinobot ["🤖 dinobot (Python · FastAPI · Discord.py)"]
        WH["POST /careeros/jobs/daily\n(Verify X-Webhook-Secret)"]
        EMB["Discord Embed Builder\ncareeros_embed.py"]
        DC["Discord Channel\nDaily Digest"]
        OB["Onboarding State Machine\nCAREER_GOAL → RESUME\n→ GITHUB → COMPLETE"]
        WH --> EMB --> DC
    end

    BC -->|"POST /ai/complete\nmodel, system, content"| BL
    BC -->|"POST /ai/embed\ntext → List[Double] 1536d"| BL
    NCR -->|"POST /careeros/jobs/daily\nDaily 08:00 UTC"| WH
    OB -->|"Upload Resume PDF\nRequest GitHub Connection"| DOM
```

---

## Connection Specifications

### careerOS → beanllm

| Direction | Endpoint | Description |
|------|-----------|------|
| careerOS → beanllm | `POST {BEANLLM_URL}/ai/complete` | Text completions (resume parsing, job normalization, advisor, explanation) |
| careerOS → beanllm | `POST {BEANLLM_URL}/ai/embed` | Text embedding vector generation (1536 dimensions for Atlas Search) |

**Payload Contracts:**
```json
// POST /ai/complete
Request:  { "model": "gpt-4o-mini", "system": "...", "content": "...", "image_base64": null }
Response: { "content": "...", "tokens_used": 412 }

// POST /ai/embed
Request:  { "text": "Java Spring Boot developer with 3 years..." }
Response: { "embedding": [0.012, -0.034, ...], "dimensions": 1536 }
```

**Model Routing Policy:**
| Use-case | Model | Reason |
|-----------|------|------|
| Resume Parsing | gpt-4o-mini | High frequency, structured schema extraction — cost efficiency |
| Job Normalization | gpt-4o-mini | Batch processing, fast throughput |
| Advisor Report | gpt-4o | Deep analytical quality |
| Match Explanation | gpt-4o | Natural language fluency |
| Text Embedding | text-embedding-3-small | Standard vector output |

**Test Isolation:**
```yaml
app.ai.provider: mock   # Stub responses instead of BeanllmAiClient
```

The default CI suite runs without live AI API calls and excludes seven tests tagged `live`.

---

### careerOS → dinobot

| Direction | Endpoint | Authentication | Trigger |
|------|-----------|------|--------|
| careerOS → dinobot | `POST /careeros/jobs/daily` | `X-Webhook-Secret` | Daily 08:00 UTC via `DailyDigestAgent` |

**Payload Example (JobCard):**
```json
{
  "sections": [
    {
      "userId": 1,
      "discordChannelId": "1234567890",
      "jobs": [
        {
          "jobId": "...",
          "title": "Backend Engineer",
          "company": "Kakao",
          "score": 91,
          "matchedSkills": ["Java", "Spring Boot", "Redis"],
          "missingSkills": ["Kafka"],
          "workType": "HYBRID",
          "country": "KR",
          "roleCategory": "BACKEND"
        }
      ]
    }
  ]
}
```

---

### dinobot → careerOS (Reverse Flow)

Sends onboarding state and files to careerOS REST endpoints.

| Step | dinobot Behavior | careerOS Target Endpoint |
|------|------------|-------------|
| CAREER_GOAL | Gather developer goals | `PATCH /api/v1/candidates/me/preferences` |
| RESUME | Download and forward attachments | `POST /api/v1/resumes` (multipart/form-data) |
| GITHUB | Gather developer username | `POST /api/v1/github/connect` |
| COMPLETE | Poll candidate graph | `GET /api/v1/candidates/me/graph` |

---

## Technical Decisions Summary

| Decision | Selection | Rationale |
|------|------|------|
| AI Provider | Proxied via beanllm | Centralized key management, model rotation, clean testing mocks |
| Notification | Webhook-driven push | Loose coupling; adding or removing alert channels requires no Java recompilation |
| Onboarding Entry | Chat UI (Discord) | Intuitive UX; state machine in python filters and manages multi-step complexity |
| Multi-Language Stack | Java (backend) + Python (agents) | Leverages Spring Boot enterprise safety + Python AI/bot ecosystem |

---

[◀ Previous (Index)](../README.md) | [Next (Backend Specs Index) ▶](../backend/README.md)

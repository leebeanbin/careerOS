# ADR-004: AI Provider 추상화 (beanllm 프록시 경유)

🌐 [English](./ADR-004-ai-provider-abstraction.md) | **한국어**

* **Status:** Accepted
* **Date:** 2025-11
* **Author(s):** leebeanbin

---

## Context & Problem Statement

CareerOS는 이력서 분석, 공고 정규화, 매칭 설명, 어드바이저 리포트, Digest 내러티브 등 6개 이상의 유스케이스에서 AI를 사용한다. 각각 최적 모델이 다르고(비용 vs. 품질), 장기적으로 모델 제공자를 교체하거나 병용할 가능성이 있다.

또한 OpenAI API를 모든 도메인 서비스에서 직접 호출하면 API 키 관리, 요청 로깅, 비용 추적이 분산된다.

---

## Decision Drivers

* 모델 교체 시 도메인 코드 변경 최소화
* 테스트 환경에서 AI 호출 없이 단위 테스트 실행 필요
* API 키 중앙 관리 + 요청 로깅 집중화
* 유스케이스별 다른 모델 크기 선택 (비용 최적화)

---

## Considered Options

1. **OpenAI SDK 직접 호출** — 각 서비스에서 직접 API 호출
2. **Spring AI** — Spring 공식 AI 추상화 레이어
3. **AiClient 인터페이스 + beanllm 프록시** ← 선택

---

## Decision Outcome

Chosen Option: **Option 3**.

`AiClient` 인터페이스를 정의하고, 실제 구현체는 **beanllm**(내부 AI 프록시 서버)을 경유한다.  

> [!TIP]
> **테스트 격리 설계**: `app.ai.provider: mock` 설정을 사용하면, AI 비용 지불이나 네트워크 지연 없이 400개가 넘는 단위 및 통합 테스트를 매우 빠르게 로컬/CI 환경에서 수행할 수 있습니다.

테스트 환경에서는 `StubAiStructuredExtractor`가 하드코딩된 결과를 반환한다.

```
global/ai/
  AiClient              ← 인터페이스 (call, callWithImage)
  EmbeddingClient       ← 인터페이스 (embed)
  BeanllmAiClient       ← 실제 구현 (provider != mock)
  BeanllmEmbeddingClient ← 실제 구현
  StubAiStructuredExtractor ← Mock (provider = mock, 테스트용)
  StubEmbeddingClient   ← Mock (provider = mock)
```

**provider 설정:**
```yaml
app.ai.provider: openai   # BeanllmAiClient 활성화
app.ai.provider: mock     # StubAiStructuredExtractor 활성화
```

**beanllm 통신:**
```
POST {beanllm-url}/ai/complete
  Request:  { model, system, content, image_base64? }
  Response: { content, tokens_used }

POST {beanllm-url}/ai/embed
  Request:  { text }
  Response: { embedding: List<Double>, dimensions: int }
```

**유스케이스별 모델 라우팅:**
```yaml
app.ai.model:
  extraction: gpt-4o-mini   # 이력서/공고 추출 (고빈도, 저비용)
  advisor: gpt-4o           # 어드바이저 (고품질 필요)
  embedding: text-embedding-3-small
app.harness.model-map:
  generate-narrative: gpt-4o  # Digest 내러티브
```

### Consequences

* **Positive:**
  - 도메인 서비스는 `AiClient` 인터페이스만 의존 → 모델 교체 시 구현체만 교체
  - `provider: mock` 으로 전환 시 AI 호출 없이 전체 테스트 실행
  - beanllm에서 요청 로깅, 비용 추적, rate limit 처리 중앙화
  - 모델 크기를 유스케이스별로 설정 파일에서 조절 가능
* **Negative/Trade-offs:**
  - beanllm이 단일 장애점 (SPOF) — 다운 시 모든 AI 기능 불가
  - beanllm 타임아웃이 EmbeddingClient에 미설정 (기본값 사용, 개선 필요)
  - 추가 네트워크 홉 1개 발생 (CareerOS → beanllm → OpenAI)

> [!WARNING]
> **추가적인 네트워크 홉과 장애 전파**: beanllm이 중간 프록시 역할을 하기 때문에 beanllm 장애 시 모든 AI 기능이 마비됩니다. 이에 대비하여 `AiFallbackPolicy` 및 규칙 기반 Fallback 기능을 백엔드에 반드시 구성해야 합니다.

---

## Options Comparison Matrix

| Criteria | OpenAI SDK 직접 | Spring AI | AiClient + beanllm |
|---|---|---|---|
| **모델 교체 용이성** | ❌ 코드 변경 | ✅ | ✅ 설정만 변경 |
| **테스트 격리** | ❌ Mock 필요 | ✅ | ✅ provider=mock |
| **API 키 중앙화** | ❌ 분산 | ✅ | ✅ beanllm 집중 |
| **Spring 의존도** | 낮음 | 높음 | 낮음 |
| **추가 서버 필요** | ❌ | ❌ | ✅ beanllm |

---

[◀ 이전](ADR-003-redis-queue-worker.ko.md) | [메인 인덱스](../../README.ko.md) | [다음 ▶](ADR-005-spring-application-event.ko.md)

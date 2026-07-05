# DL-003: 소형 모델 정확도를 위한 브랜치 범위(branch-scoped) Few-Shot 메모리

🌐 [English](./DL-003-branch-scoped-few-shot-memory.md) | **한국어**

* **날짜:** 2026-07
* **상태:** 확정 (설계만 확정 — 구현은 후속)

---

## 결정

어드바이저의 few-shot 근거 데이터를, `gap_ranker_samples`를 flat하게 무제한 스캔하는 대신 **MongoDB에 저장된 브랜치 키(branch key) + 용량 상한 메모리 노드**로 구조화한다:

- **branch key:** `(primaryRole, skillCategory)` — 실제 트리/그래프가 아니라 2단계 복합 키. `skillCategory`는 이미 있는 `SkillTaxonomy.category` 필드를 그대로 사용.
- **가지당 용량:** `K = 4`개 예시.
- **삽입/교체 정책:** FIFO(최신순)가 아니라 품질·다양성 기반. `hasDisagreement = false`(규칙 기반 분류와 LLM 판단이 일치한 확정 예시)를 우선 보관하며, 가지가 꽉 찼을 때 새 예시가 기존 예시와 `gapType` 결과가 겹치면 오래된 걸 밀어내는 대신 **새 예시를 거부**한다.
- **가지 깊이:** 2단계부터 시작. 가지당 예시 수가 이를 정당화할 만큼 쌓이기 전까지는 3단계(`+ gapType`)로 세분화하지 않는다.

이것은 "리소스를 제한된 상태로 유지하면서 소형 로컬 모델의 정확도를 어떻게 끌어올릴 것인가"에 대한 답이며, 벡터 DB나 그래프 DB가 아니라 MongoDB의 문서 모델을 그대로 활용한다.

---

## 배경

비용·지연 문제로 소형 로컬 모델(`qwen3` 계열, Ollama 경유 — ADR-004 AI 프로바이더 추상화 참고)로 전환한 뒤, 원시 추론 능력이 클라우드 대형 모델 대비 떨어진다. 소형 모델은 스키마 드리프트와 `gapType` 같은 판단성 분류에 더 취약하고, 대형 모델보다 in-context 예시 하나에 훨씬 민감하게 반응한다(대형 모델은 zero-shot으로도 웬만큼 추론 가능).

단순한 해법 — 계속 늘어나는 `gap_ranker_samples`에서 무작위 또는 최신 예시 몇 개를 few-shot으로 주입 — 은 두 가지 문제가 있다:

1. **무제한 리소스 증가**: 용량 상한이 없으면 컬렉션도, 그걸 매 요청마다 스캔/랭킹하는 비용도 계속 자란다.
2. **관련 없는 근거**: `BACKEND_ENGINEER` 후보에게 `FRONTEND_ENGINEER` 예시는 도움이 안 되는데, flat 스캔으로는 비싼 유사도 검색이나 임의 필터링 없이는 관련성을 보장할 수 없다.

선택한 설계는 메모리를 작고 인덱싱된 "가지"로 나눠서, 조회는 인덱스 히트 1회(`findOne()`)로 끝나고, 가지당 저장량은 구조적으로 상한이 걸리게 한다 — 무제한 증가도, 전체 컬렉션 스캔도 없다.

---

## 근거가 된 문헌

- **[RAPTOR: Recursive Abstractive Processing for Tree-Organized Retrieval](https://arxiv.org/abs/2401.18059)** ([공식 구현](https://github.com/parthsarthi03/raptor)) — 계층적/트리형 검색이 이미 검증되어 동작하는 패턴임을 확인해준다(재귀적으로 클러스터링·요약하고 여러 레벨을 오가며 검색). "너무 깊게 가지를 나누면 안 된다"는 경고의 근거이기도 하다 — 레벨이 세분화될수록 각 노드가 가진 데이터가 희소해지므로, 이 설계가 3단계가 아니라 2단계에서 멈추는 이유.
- **[Efficient and Effective In-context Demonstration Selection with Coreset](https://arxiv.org/pdf/2511.08977)** — 단순 유사도 기반이나 최신순 선택이 아니라, 클러스터-가지치기로 작고 **다양한** coreset을 구성. 교체 정책의 "결과가 겹치는 예시는 거부한다" 부분의 근거.
- **["Learning What Not to Forget": Long-Horizon Agent Memory from a Few Kilobytes of Learning](https://arxiv.org/pdf/2606.20954)** — 용량이 제한된 에이전트 메모리에서, 단순 최신순 교체보다 효용성(utility) 기반 보관이 더 낫고, 원본 에피소드(확정된 실제 예시)를 그대로 보관하는 쪽이 강제 요약/압축보다 성능이 좋음을 실증. 각 브랜치 노드에 `GapRankerSample`의 실제 예시를 요약하지 않고 그대로 저장하는 근거.
- **[LangChain `SemanticSimilarityExampleSelector`](https://python.langchain.com/v0.2/api_reference/core/example_selectors/langchain_core.example_selectors.semantic_similarity.SemanticSimilarityExampleSelector.html)** — 실제 프로덕션에서 널리 쓰이는 기본값 `k=4`. 임의로 숫자를 정하는 대신 이 값을 가지당 용량의 출발점으로 삼음.
- **Liu et al. (2022)**, ICL 기초 연구 — 의미적/범주적으로 유사한 예시가 무작위 예시보다 일관되게 낫다는 것을 보여줌. 임의 분할이 아니라 실제 범주 키(`role` + `skillCategory`)를 쓰는 근거.

### 참고용 대안 (지금은 보류)

**[HuggingFace SetFit](https://github.com/huggingface/setfit)** — 문장 임베딩만으로 클래스당 소수 예시에서 작은 분류기를 학습, LLM 호출이 필요 없음. `GapType`이 7종으로 고정된 분류 문제이므로, 가지마다 확정 예시가 충분히 쌓이면 `gapType` 판단 자체를 LLM 대신 SetFit 분류기로 대체하는 것도 후속 단계로 고려할 만하다(해당 판단엔 LLM 호출이 아예 필요 없어짐). 이번 결정의 범위는 아니며, 브랜치 데이터가 학습에 충분히 쌓인 뒤 재검토.

---

## 적용 범위 (계획)

- 브랜치 노드 저장: `GapRankerSample`에 필드를 추가하거나, `(primaryRole, skillCategory)`로 키잉된 소형 전용 컬렉션 신설 — 문서당 4개 예시 상한(`$push` + `$slice`).
- `AdvisorReportGenerator`: `generateAdvisorReport` 호출 전에 해당 브랜치 노드를 조회해 few-shot으로 주입.
- `skillCategory`는 기존 `SkillTaxonomy.category` 필드를 그대로 사용 — 새 택소노미 불필요.

---

## 추가 결정 (2026-07): 노화(staleness)는 시간이 아니라 버전 기준

구현하면서 빈틈이 드러났다: 브랜치의 gapType 슬롯 4개가 다 차면, `offer()`는 그걸 다시 바꿀 방법이 없었다 — `SkillGapAnalyzer`의 분류 로직이 나중에 개선돼도, 확정 예시는 영원히 그대로 박제된다. 시간 기반 해법(`AiCallHistory`처럼 90일 TTL)을 검토했지만 기각했다: recency는 DL-003이 이미 품질·다양성 대신 거부한 바로 그 교체 기준이라, 경과 시간으로 노화를 판단하면 그걸 몰래 다시 끌어오는 셈이 된다.

대신, 노화의 기준을 "왜 틀려질 수 있는가"에 직접 연결했다: 그 예시를 검증했던 규칙 분류기 자체가 바뀌었을 때. 이는 이 코드베이스에 이미 있는, 실제로 동작하는 패턴을 그대로 모사한 것이다 — `CandidateGraphBuilder.generateEmbedding()`은 캐시 키를 `ContentHash.sha256(embeddingClient.embedModel() + "|" + input)`로 잡아서, 경과 시간이 아니라 **모델이 바뀌었을 때** 캐시를 무효화한다.

적용: `SkillGapAnalyzer.RULE_VERSION`(분류 로직이 의미 있게 바뀔 때 수동으로 올림)을 모든 `AdvisorFewShotBranch.Example`에 저장한다. `offer()`는 이제 같은 gapType을 차지한 기존 예시의 `ruleVersion`이 새 후보보다 오래됐으면 거부 대신 **교체**한다 — 같은 버전끼리의 중복은 여전히 거부되어, 위의 다양성 정책은 그대로 유지된다.

---

[◀ 이전](DL-002-event-listener-phase.ko.md) | [메인 인덱스](../../README.ko.md) | [다음 ▶](DL-004-local-dev-memory-budget.ko.md)

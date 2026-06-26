# ADR-007: 결정론적 매칭 점수 (AI 생성 대신 공식 기반)

🌐 [English](./ADR-007-deterministic-match-scoring.md) | **한국어**

* **Status:** Accepted
* **Date:** 2025-11
* **Author(s):** leebeanbin

---

## Context & Problem Statement

이력서와 채용 공고의 매칭 점수를 어떻게 산출할지 결정이 필요했다. 사용자는 "왜 이 점수가 나왔는지" 설명할 수 있는 투명성을 요구하고, 동일 입력에서 항상 동일한 결과를 기대한다.

AI 모델에 점수를 생성하게 하면 결과가 불확정적이고, 비용이 높으며, 모델 변경 시 점수 분포가 전면 변경되는 위험이 있다.

---

## Decision Drivers

* 점수 설명 가능성 — 사용자에게 "왜 75점인지" 보여줘야 함
* 재현성 — 동일 이력서 + 동일 공고 = 동일 점수 (AI 비결정성 배제)
* AI 비용 — 수백만 건의 매칭 계산 시 AI 호출 비용 폭발 방지
* 빠른 재계산 — 이력서 수정 / 공고 만료 등 이벤트 발생 시 즉시 재계산

---

## Considered Options

1. **AI 생성 점수** — LLM에 이력서 + JD를 주고 점수 반환 요청
2. **벡터 유사도만** — 임베딩 코사인 유사도를 점수로 사용
3. **가중치 기반 결정론적 공식** ← 선택
4. **공식 + AI 보정** — 공식 점수 후 AI로 미세 조정

---

## Decision Outcome

Chosen Option: **Option 3**.

`MatchCalculator`가 5개 차원을 계산하고 `ScoreBreakdown.of()`로 가중 합산한다.

**점수 공식 (`MatchCalculator.calculate`):**

```
totalScore = skillScore  × 0.45
           + evidenceScore × 0.25
           + roleScore    × 0.15
           + preferenceScore × 0.10
           + freshnessScore  × 0.05
```

**차원별 계산 방식:**

| 차원 | 가중치 | 산출 방법 |
|------|--------|---------|
| **skillScore** | 45% | 필수/우대 스킬 매칭율. 우대 스킬은 weight × 0.5 적용 |
| **evidenceScore** | 25% | 필수 스킬별 증거 강도 (STRONG=1.0, MODERATE=0.6, WEAK=0.3) |
| **roleScore** | 15% | CandidateGraph.roleFits에서 공고 RoleCategory에 해당하는 fitScore |
| **preferenceScore** | 10% | remoteType, employmentType, country 선호 일치율 |
| **freshnessScore** | 5% | 그래프 갱신 경과일 (≤7d=100, ≤30d=70, ≤90d=40, >90d=10) |

**ScoreBreakdown 저장 구조 (MongoDB):**
```json
{
  "skillMatch": 82.5,
  "evidenceMatch": 60.0,
  "roleFit": 100.0,
  "preferenceFit": 66.7,
  "freshness": 100.0,
  "totalScore": 79.5
}
```

**AI 활용 범위 (의도적 제한):**
- 점수 계산: ❌ AI 미사용
- 점수 설명 텍스트 생성: ✅ AI 사용 (어드바이저 리포트, MatchCalculatorTool via Harness)

> [!NOTE]
> AI는 점수 연산(가중합 등)에는 관여하지 않으며, 최종 산출된 수치 지표와 증거를 기반으로 사용자에게 "왜 이 점수가 책정되었고 어떻게 보완해야 하는지" 친절하게 해설하는 영역(설명 생성)에만 의도적으로 국한시켜 활용합니다.

### Consequences

* **Positive:**
  - 동일 입력 = 동일 출력 (재현성 100%)
  - ScoreBreakdown 필드별로 "왜 낮은지" 사용자에게 설명 가능
  - Worker가 AI 호출 없이 재계산 → 비용 제로, 레이턴시 낮음
  - 가중치 조정이 설정 변경 없이 코드 상수 수정으로 가능
* **Negative/Trade-offs:**
  - 스킬명 정규화 없이 문자열 비교 → "Python" vs "python3" 불일치 가능
  - 가중치(0.45/0.25/0.15/0.10/0.05)가 주관적 — 사용자 데이터 기반 검증 필요
  - 임베딩 벡터(1536차원)는 유사 공고 검색(Atlas Vector Search)에만 사용, 매칭 점수에 미반영

> [!WARNING]
> **스킬 정규화 유의사항**: 단순 문자열 매칭 시 대소문자나 유의어(ex. `Spring` vs `Spring Boot`, `React` vs `ReactJS`) 문제로 오차가 발생할 수 있습니다. 이를 극복하기 위해 `domain/taxonomy/`의 스킬 정규화 모듈을 통해 표준 스킬명으로 치환하여 비교를 수행합니다.

---

## Options Comparison Matrix

| Criteria | AI 생성 | 벡터 유사도 | 결정론적 공식 | 공식 + AI 보정 |
|---|---|---|---|---|
| **재현성** | ❌ | ✅ | ✅ | ⚠️ |
| **설명 가능성** | ⚠️ 불투명 | ❌ | ✅ 차원별 | ✅ |
| **AI 비용** | 높음 | ❌ 없음 | ❌ 없음 | 중간 |
| **정확도** | ✅ 높음 | 중간 | 중간 | ✅ 높음 |
| **재계산 속도** | 느림 (LLM) | 빠름 | 빠름 | 느림 |
| **MVP 적합성** | ❌ 비용 | ⚠️ 단순 | ✅ | ⚠️ 복잡 |

---

[◀ 이전](ADR-006-modular-monolith.ko.md) | [메인 인덱스](../../README.ko.md) | [다음 ▶](../infra/README.ko.md)

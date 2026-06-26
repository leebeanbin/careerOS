# ADR-007: Deterministic Match Scoring (Formula-based instead of AI-generated)

🌐 **English** | [한국어](./ADR-007-deterministic-match-scoring.ko.md)

* **Status:** Accepted
* **Date:** 2025-11
* **Author(s):** leebeanbin

---

## Context & Problem Statement

We needed to decide how to calculate the matching score between a resume and a job posting. Users require transparency to understand "why this score was given," and always expect identical inputs to yield identical results.

Generating scores using AI models risks non-deterministic outputs, high API costs, and a complete shift in the score distribution whenever the model is upgraded.

---

## Decision Drivers

* Score Explainability — Need to show users why they received a specific score (e.g., 75 points).
* Reproducibility — Same resume + same job = same score (eliminates AI non-determinism).
* AI Cost — Avoid explosive AI calling costs when calculating millions of matches.
* Fast Recalculation — Trigger instant recalculation upon events like resume modification or job posting expiration.

---

## Considered Options

1. **AI-Generated Score** — Provide resume + JD to LLM and request a score.
2. **Vector Similarity Only** — Use cosine similarity of embeddings as the score.
3. **Weighted Deterministic Formula** ← Selected
4. **Formula + AI Calibration** — Run a formula first, then fine-tune using AI.

---

## Decision Outcome

Chosen Option: **Option 3**.

`MatchCalculator` calculates 5 dimensions and computes a weighted sum via `ScoreBreakdown.of()`.

**Score Formula (`MatchCalculator.calculate`):**

```
totalScore = skillScore  × 0.45
           + evidenceScore × 0.25
           + roleScore    × 0.15
           + preferenceScore × 0.10
           + freshnessScore  × 0.05
```

**Dimension Calculation Methods:**

| Dimension | Weight | Calculation Method |
|------|--------|---------|
| **skillScore** | 45% | Required/preferred skill matching rate. Preferred skills are weighted at 0.5. |
| **evidenceScore** | 25% | Strength of evidence per required skill (STRONG=1.0, MODERATE=0.6, WEAK=0.3). |
| **roleScore** | 15% | fitScore corresponding to the job's RoleCategory in `CandidateGraph.roleFits`. |
| **preferenceScore** | 10% | Match rate of remoteType, employmentType, and country preferences. |
| **freshnessScore** | 5% | Days elapsed since graph update (≤7d=100, ≤30d=70, ≤90d=40, >90d=10). |

**ScoreBreakdown MongoDB Storage Structure:**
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

**AI Scope of Utilization (Intentionally Restricted):**
- Score Calculation: ❌ AI not used.
- Score Explanation Text Generation: ✅ AI used (AI Advisor Report, MatchCalculatorTool via Harness).

> [!NOTE]
> AI is not involved in calculating the raw scores. Its role is strictly focused on post-calculation narrative generation, explaining to the user in natural language why a specific score was awarded and what steps they can take to improve it.

### Consequences

* **Positive:**
  - Same input = same output (100% reproducibility).
  - Explainable to the user field-by-field in `ScoreBreakdown`.
  - Recalculations are done by the Worker without AI calls → zero AI cost, low latency.
  - Adjust weights through code constants easily.
* **Negative/Trade-offs:**
  - String comparison without skill name normalization → potential mismatch of "Python" vs "python3".
  - Weights are subjective — needs validation against user interaction data.
  - Embedding vectors (1536-dim) are only used for similar job search (Atlas Vector Search), not in match scoring.

> [!WARNING]
> **Skill Name Normalization Risk**: Simple exact string matching can fail due to letter casing or abbreviation differences (e.g. `Spring` vs `Spring Boot` or `React` vs `ReactJS`). To bypass this, standard name lookup mapping via the `domain/taxonomy/` module is used.

---

## Options Comparison Matrix

| Criteria | AI-Generated | Vector Similarity | Deterministic Formula | Formula + AI Calibration |
|---|---|---|---|---|
| **Reproducibility** | ❌ | ✅ | ✅ | ⚠️ |
| **Explainability** | ⚠️ Opaque | ❌ | ✅ By Dimension | ✅ |
| **AI Cost** | High | ❌ None | ❌ None | Medium |
| **Accuracy** | ✅ High | Medium | Medium | ✅ High |
| **Recalculation Speed** | Slow (LLM) | Fast | Fast | Slow |
| **MVP Suitability** | ❌ Costly | ⚠️ Simple | ✅ | ⚠️ Complex |

---

[◀ Previous](ADR-006-modular-monolith.md) | [Main Index](../../README.md) | [Next ▶](../infra/README.md)

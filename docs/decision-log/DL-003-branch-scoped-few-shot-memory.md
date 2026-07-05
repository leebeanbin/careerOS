# DL-003: Branch-Scoped Few-Shot Memory for Small-Model Accuracy

🌐 **English** | [한국어](./DL-003-branch-scoped-few-shot-memory.ko.md)

* **Date:** 2026-07
* **Status:** Decided (design only — implementation pending)

---

## Decision

Structure the advisor's few-shot grounding as **branch-keyed, capacity-bounded memory nodes** stored in MongoDB, instead of a flat, unbounded scan over `gap_ranker_samples`:

- **Branch key:** `(primaryRole, skillCategory)` — a 2-level compound key, not a literal tree/graph. `skillCategory` comes from the existing `SkillTaxonomy.category` field.
- **Capacity per branch:** `K = 4` examples.
- **Insertion/eviction policy:** quality- and diversity-aware, not FIFO/recency-based. Prefer keeping examples where `hasDisagreement = false` (rule and LLM classification agreed); when a branch is full, reject a new example if it duplicates an existing example's `gapType` outcome rather than evicting the oldest entry.
- **Branch depth:** start at 2 levels. Do not add a third level (`+ gapType`) until per-branch example counts justify the extra fragmentation.

This directly answers: *how do we raise a small local model's accuracy using bounded resources, leveraging MongoDB's document model rather than a vector DB or graph DB.*

---

## Background

After switching to small local models (the `qwen3` class, via Ollama — see the AI-provider ADR-004) for cost/latency reasons, raw reasoning capacity drops relative to larger cloud models. Small models are more prone to schema drift and weaker judgment calls (e.g., `gapType` classification), and benefit disproportionately from concrete in-context examples compared to large models, which can often reason acceptably zero-shot.

The naive fix — inject a few random or most-recent examples from the growing `gap_ranker_samples` collection as few-shot — has two problems:

1. **Unbounded resource growth**: no capacity limit means the collection (and any per-request scan/rank over it) grows without bound.
2. **Irrelevant grounding**: a `BACKEND_ENGINEER` candidate doesn't benefit from a `FRONTEND_ENGINEER` example; a flat scan can't guarantee relevance without either an expensive similarity search or arbitrary filtering.

The chosen design scopes memory into small, indexed "branches" so retrieval is a single indexed `findOne()` and per-branch storage is capacity-bounded by construction — no unbounded growth, no full-collection scan.

---

## Research Grounding

- **[RAPTOR: Recursive Abstractive Processing for Tree-Organized Retrieval](https://arxiv.org/abs/2401.18059)** ([official implementation](https://github.com/parthsarthi03/raptor)) — validates hierarchical/tree-structured retrieval as an established, working pattern (recursively cluster + summarize, retrieve across levels). Also the source of the "don't go too deep" caution: overly fine-grained levels fragment the data each node holds, which is why branching stops at 2 levels here rather than 3.
- **[Efficient and Effective In-context Demonstration Selection with Coreset](https://arxiv.org/pdf/2511.08977)** — cluster-and-prune construction of a small, *diverse* coreset for in-context demonstrations, rather than a naive similarity-only or recency-only selection. Backs the "reject near-duplicate outcomes" part of the eviction policy.
- **["Learning What Not to Forget": Long-Horizon Agent Memory from a Few Kilobytes of Learning](https://arxiv.org/pdf/2606.20954)** — utility-aware retention outperforms naive recency-based eviction for bounded agent memory; retaining raw episodes (the actual confirmed example) outperforms forced summarization/abstraction. Backs storing the real `GapRankerSample` example verbatim in each branch node rather than a compressed summary.
- **[LangChain `SemanticSimilarityExampleSelector`](https://python.langchain.com/v0.2/api_reference/core/example_selectors/langchain_core.example_selectors.semantic_similarity.SemanticSimilarityExampleSelector.html)** — real, widely-deployed production default of `k=4`. Used as the concrete starting point for per-branch capacity rather than picking an arbitrary number.
- **Liu et al. (2022)**, foundational ICL work — semantically/categorically similar examples reliably outperform random ones for in-context learning; supports using a real categorical key (`role` + `skillCategory`) rather than an arbitrary partition.

### Noted alternative, deferred

**[HuggingFace SetFit](https://github.com/huggingface/setfit)** — trains a small classifier from a handful of labeled examples per class using sentence embeddings, without an LLM call. Since `GapType` is a fixed 7-category classification problem, once branches accumulate enough confirmed examples, replacing the LLM-based `gapType` judgment with a SetFit classifier trained on that data is a plausible later step (no LLM call needed for that specific decision at all). Not part of this decision — revisit once branch data volume is large enough to train on.

---

## Scope of Application (planned)

- Branch node storage: either a new field/shape on `GapRankerSample` or a small dedicated collection keyed by `(primaryRole, skillCategory)`, capped at 4 examples per document (`$push` + `$slice`).
- `AdvisorReportGenerator`: look up the matching branch node before calling `generateAdvisorReport`, inject its examples as few-shot in the prompt.
- `skillCategory` sourced from the existing `SkillTaxonomy.category` field — no new taxonomy needed.

---

## Addendum (2026-07): Staleness — version-gated, not time-gated

Implementation surfaced a gap: once a branch's 4 gapType slots fill, `offer()` had no way to ever change them again — a confirmed example is frozen forever, even after `SkillGapAnalyzer`'s classification logic improves. A time-based fix (e.g., a 90-day TTL, mirroring `AiCallHistory`) was considered and rejected: recency is exactly the eviction signal DL-003 already rejected in favor of quality/diversity, so gating staleness on elapsed time would quietly reintroduce it.

Instead, staleness is tied to *why* an example could become wrong: the rule classifier it was validated against changed. This mirrors an existing, working pattern in this codebase — `CandidateGraphBuilder.generateEmbedding()` keys its cache on `ContentHash.sha256(embeddingClient.embedModel() + "|" + input)`, so a model change (not elapsed time) invalidates the cache.

Applied here: `SkillGapAnalyzer.RULE_VERSION` (bump manually when classification logic changes meaningfully) is stored on every `AdvisorFewShotBranch.Example`. `offer()` now replaces a same-gapType occupant when its `ruleVersion` is older than the candidate's, instead of only rejecting outright — a same-version duplicate is still rejected, preserving the diversity policy above.

---

[◀ Previous](DL-002-event-listener-phase.md) | [Main Index](../../README.md) | [Next ▶](DL-004-local-dev-memory-budget.md)

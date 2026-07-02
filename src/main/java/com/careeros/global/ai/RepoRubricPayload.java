package com.careeros.global.ai;

import java.util.List;

/** Rubric-based repository quality scores from the LLM judge (design doc Layer B). */
public record RepoRubricPayload(List<RubricItem> rubrics) {

    public record RubricItem(String category, int score, String reason) {}
}

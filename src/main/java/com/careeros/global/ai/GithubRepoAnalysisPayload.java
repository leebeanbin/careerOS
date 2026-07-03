package com.careeros.global.ai;

import java.util.List;

/**
 * Combined per-repository AI analysis: skill extraction + quality rubric
 * in ONE LLM call (previously two separate calls per repo).
 */
public record GithubRepoAnalysisPayload(List<String> skills, List<RubricItem> rubrics) {

    public record RubricItem(String category, int score, String reason) {}
}

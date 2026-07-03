package com.careeros.domain.github.service;

import com.careeros.domain.github.client.GithubRepositoryFile;
import com.careeros.domain.github.entity.GithubRepositoryAnalysis.RubricScore;
import com.careeros.global.ai.AiStructuredExtractor;
import com.careeros.global.ai.RepoRubricPayload;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * LLM judge for repository quality (design doc Layer B).
 * Scores Testing/Documentation/Deployment/Architecture 0-5 with reasons.
 * Failures never break analysis — returns null (= not scored), distinct from
 * an empty list (= judged, nothing scorable), so an AI outage doesn't
 * masquerade as a zero-quality repo.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class RepoRubricScorer {

    private static final int MAX_TREE_PATHS = 200;

    private final AiStructuredExtractor aiExtractor;

    public List<RubricScore> score(String repositoryFullName, List<GithubRepositoryFile> files) {
        String content = buildContent(files);
        if (content.isBlank()) return List.of();
        try {
            RepoRubricPayload payload = aiExtractor.scoreRepositoryRubric(content);
            if (payload.rubrics() == null) return List.of();
            return payload.rubrics().stream()
                    .map(r -> new RubricScore(r.category(), clamp(r.score()), r.reason()))
                    .toList();
        } catch (Exception e) {
            log.warn("Rubric scoring failed for {} — stored as not-scored: {}", repositoryFullName, e.getMessage());
            return null;
        }
    }

    // rubric-relevant markers surface first so the 200-path cap never hides them
    private static final List<String> PRIORITY_MARKERS = List.of(
            "test", "spec", "docs", ".github", "migration", "docker", "openapi", "swagger");

    private String buildContent(List<GithubRepositoryFile> files) {
        if (files.isEmpty()) return "";
        StringBuilder sb = new StringBuilder("=== Repository structure ===\n");
        files.stream()
                .map(GithubRepositoryFile::path)
                .sorted((a, b) -> Boolean.compare(isPriority(b), isPriority(a)))
                .limit(MAX_TREE_PATHS)
                .forEach(p -> sb.append(p).append("\n"));
        sb.append("\n").append(GithubFileContent.combine(files));
        return sb.toString().strip();
    }

    private boolean isPriority(String path) {
        String lower = path.toLowerCase();
        return PRIORITY_MARKERS.stream().anyMatch(lower::contains);
    }

    private int clamp(int score) {
        return Math.max(0, Math.min(5, score));
    }
}

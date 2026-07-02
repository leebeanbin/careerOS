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
 * Failures never break analysis — returns empty list.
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
            log.warn("Rubric scoring failed for {}: {}", repositoryFullName, e.getMessage());
            return List.of();
        }
    }

    private String buildContent(List<GithubRepositoryFile> files) {
        StringBuilder sb = new StringBuilder("=== Repository structure ===\n");
        files.stream()
                .map(GithubRepositoryFile::path)
                .limit(MAX_TREE_PATHS)
                .forEach(p -> sb.append(p).append("\n"));
        sb.append("\n");
        for (GithubRepositoryFile file : files) {
            if (file.content() == null || file.content().isBlank()) continue;
            sb.append("=== ").append(file.path()).append(" ===\n");
            sb.append(file.content()).append("\n\n");
        }
        return files.isEmpty() ? "" : sb.toString().strip();
    }

    private int clamp(int score) {
        return Math.max(0, Math.min(5, score));
    }
}

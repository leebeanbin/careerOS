package com.careeros.domain.github.service;

import com.careeros.domain.candidate.entity.EvidenceStrength;
import com.careeros.domain.github.client.GithubRepositoryFile;
import com.careeros.domain.github.client.GithubRestClient;
import com.careeros.domain.github.entity.GithubRepositoryAnalysis.RubricScore;
import com.careeros.global.ai.AiStructuredExtractor;
import com.careeros.global.ai.GithubRepoAnalysisPayload;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Per-repository AI analysis: skill extraction + quality rubric in ONE LLM call
 * (replaces the former AiGithubEvidenceExtractor + RepoRubricScorer pair, which
 * built the same prompt content twice and made two calls per repo).
 * Failures never break analysis: empty skills + null rubrics (= not scored,
 * distinct from an empty list = judged, nothing scorable).
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class AiRepoAnalyzer {

    private static final int MAX_TREE_PATHS = 200;

    // rubric-relevant markers surface first so the path cap never hides them
    private static final List<String> PRIORITY_MARKERS = List.of(
            "test", "spec", "docs", ".github", "migration", "docker", "openapi", "swagger");

    // derived from the fetch list so new fetched files (e.g. CI workflows) count
    // as config evidence automatically; README stays WEAK-only
    private static final Set<String> CONFIG_FILES = GithubRestClient.TARGET_FILES.stream()
            .filter(p -> !p.equals("README.md"))
            .collect(Collectors.toUnmodifiableSet());

    private final AiStructuredExtractor aiExtractor;

    public record Result(List<RepositoryFileAnalyzer.SkillFinding> skillFindings,
                         List<RubricScore> rubrics) {
        public static Result empty() {
            return new Result(List.of(), List.of());
        }
        public static Result failed() {
            return new Result(List.of(), null);
        }
    }

    public Result analyze(String repositoryFullName, List<GithubRepositoryFile> files) {
        String content = buildContent(files);
        if (content.isBlank()) return Result.empty();

        GithubRepoAnalysisPayload payload;
        try {
            payload = aiExtractor.analyzeGithubRepository(content);
        } catch (Exception e) {
            log.warn("AI repo analysis failed for {} — rubric stored as not-scored: {}",
                    repositoryFullName, e.getMessage());
            return Result.failed();
        }

        List<String> loweredConfigContents = files.stream()
                .filter(f -> CONFIG_FILES.contains(f.path()) && f.content() != null)
                .map(f -> f.content().toLowerCase())
                .toList();
        List<RepositoryFileAnalyzer.SkillFinding> findings = payload.skills() == null ? List.of() :
                payload.skills().stream()
                        .map(skill -> new RepositoryFileAnalyzer.SkillFinding(
                                skill, inferStrength(skill, loweredConfigContents)))
                        .toList();
        List<RubricScore> rubrics = payload.rubrics() == null ? List.of() :
                payload.rubrics().stream()
                        .map(r -> new RubricScore(r.category(), clamp(r.score()), r.reason()))
                        .toList();
        return new Result(findings, rubrics);
    }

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

    private EvidenceStrength inferStrength(String skill, List<String> loweredConfigContents) {
        // word-boundary match so "Go" doesn't hit "mongodb" or "category"
        Pattern word = Pattern.compile("\\b" + Pattern.quote(skill.toLowerCase()) + "\\b");
        boolean inConfigFile = loweredConfigContents.stream()
                .anyMatch(content -> word.matcher(content).find());
        // Config files (build.gradle, Dockerfile, CI, etc.) → MODERATE; README-only → WEAK
        return inConfigFile ? EvidenceStrength.MODERATE : EvidenceStrength.WEAK;
    }

    private int clamp(int score) {
        return Math.max(0, Math.min(5, score));
    }
}

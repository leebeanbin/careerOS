package com.careeros.domain.github.service.analyzer;

import com.careeros.domain.candidate.entity.EvidenceStrength;
import com.careeros.domain.github.client.GithubRepositoryFile;
import com.careeros.domain.github.service.RepositoryFileAnalyzer;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Deterministic repository-structure checks (design doc "Layer A: Rule/Static Analyzer").
 * Works on tree paths only — no file content needed.
 * Layer detection matches whole directory segments so "microservice" or
 * k8s "serviceaccount.yaml" never trip it.
 */
@Component
public class StructureAnalyzer implements RepositoryFileAnalyzer {

    /** SkillGapAnalyzer keys DOCUMENTATION_GAP detection on this exact name — keep in sync via this constant. */
    public static final String API_DOC_SKILL = "API Documentation";

    private static final Set<String> CONTROLLER_DIRS = Set.of("controller", "controllers");
    private static final Set<String> SERVICE_DIRS = Set.of("service", "services");
    private static final Set<String> REPOSITORY_DIRS = Set.of("repository", "repositories", "dao");

    private static final Set<String> MIGRATION_MARKERS = Set.of(
            "db/migration/", "db/changelog/", "flyway", "liquibase", "migrations/", "alembic/"
    );

    private static final Set<String> API_DOC_MARKERS = Set.of(
            "openapi", "swagger", "api-docs", "docs/api"
    );

    @Override
    public List<SkillFinding> analyze(String repositoryFullName, List<GithubRepositoryFile> files) {
        List<String> paths = files.stream()
                .map(f -> f.path().toLowerCase())
                .toList();
        Set<String> dirSegments = paths.stream()
                .flatMap(p -> {
                    String[] segs = p.split("/");
                    return Arrays.stream(segs, 0, Math.max(0, segs.length - 1));
                })
                .collect(Collectors.toSet());

        List<SkillFinding> findings = new ArrayList<>();

        boolean hasController = CONTROLLER_DIRS.stream().anyMatch(dirSegments::contains);
        boolean hasService = SERVICE_DIRS.stream().anyMatch(dirSegments::contains);
        boolean hasRepository = REPOSITORY_DIRS.stream().anyMatch(dirSegments::contains);
        if (hasController && hasService && hasRepository) {
            findings.add(new SkillFinding("Layered Architecture", EvidenceStrength.STRONG));
        }

        if (paths.stream().anyMatch(p -> MIGRATION_MARKERS.stream().anyMatch(p::contains))) {
            findings.add(new SkillFinding("DB Migration", EvidenceStrength.STRONG));
        }

        if (paths.stream().anyMatch(p -> API_DOC_MARKERS.stream().anyMatch(p::contains))) {
            findings.add(new SkillFinding(API_DOC_SKILL, EvidenceStrength.MODERATE));
        }

        return findings;
    }
}

package com.careeros.domain.github.service.analyzer;

import com.careeros.domain.candidate.entity.EvidenceStrength;
import com.careeros.domain.github.client.GithubRepositoryFile;
import com.careeros.domain.github.service.RepositoryFileAnalyzer;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Deterministic repository-structure checks (design doc "Layer A: Rule/Static Analyzer").
 * Works on tree paths only — no file content needed.
 */
@Component
public class StructureAnalyzer implements RepositoryFileAnalyzer {

    private static final Set<String> MIGRATION_MARKERS = Set.of(
            "db/migration/", "db/changelog/", "flyway", "liquibase", "migrations/", "alembic/"
    );

    private static final Set<String> API_DOC_MARKERS = Set.of(
            "openapi", "swagger", "api-docs", "docs/api"
    );

    @Override
    public List<SkillFinding> analyze(String repositoryFullName, List<GithubRepositoryFile> files) {
        Set<String> paths = files.stream()
                .map(f -> f.path().toLowerCase())
                .collect(Collectors.toSet());

        List<SkillFinding> findings = new ArrayList<>();

        boolean hasController = paths.stream().anyMatch(p -> p.contains("controller"));
        boolean hasService = paths.stream().anyMatch(p -> p.contains("service"));
        boolean hasRepository = paths.stream().anyMatch(p -> p.contains("repository") || p.contains("/dao/"));
        if (hasController && hasService && hasRepository) {
            findings.add(new SkillFinding("Layered Architecture", EvidenceStrength.STRONG));
        }

        if (paths.stream().anyMatch(p -> MIGRATION_MARKERS.stream().anyMatch(p::contains))) {
            findings.add(new SkillFinding("DB Migration", EvidenceStrength.STRONG));
        }

        if (paths.stream().anyMatch(p -> API_DOC_MARKERS.stream().anyMatch(p::contains))) {
            findings.add(new SkillFinding("API Documentation", EvidenceStrength.MODERATE));
        }

        return findings;
    }
}

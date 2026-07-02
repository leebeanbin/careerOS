package com.careeros.domain.github.service.analyzer;

import com.careeros.domain.candidate.entity.EvidenceStrength;
import com.careeros.domain.github.client.GithubRepositoryFile;
import com.careeros.domain.github.service.RepositoryFileAnalyzer;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class StructureAnalyzerTest {

    StructureAnalyzer analyzer = new StructureAnalyzer();

    private GithubRepositoryFile pathOnly(String path) {
        return new GithubRepositoryFile(path, null, null);
    }

    @Test
    void analyze_layeredPaths_detectsLayeredArchitecture() {
        List<GithubRepositoryFile> files = List.of(
                pathOnly("src/main/java/com/app/user/controller/UserController.java"),
                pathOnly("src/main/java/com/app/user/service/UserService.java"),
                pathOnly("src/main/java/com/app/user/repository/UserRepository.java"));

        List<RepositoryFileAnalyzer.SkillFinding> findings = analyzer.analyze("owner/repo", files);

        assertThat(findings).anyMatch(f ->
                f.skillName().equals("Layered Architecture") && f.strength() == EvidenceStrength.STRONG);
    }

    @Test
    void analyze_controllerOnly_noLayeredFinding() {
        List<GithubRepositoryFile> files = List.of(
                pathOnly("src/main/java/com/app/controller/UserController.java"));

        List<RepositoryFileAnalyzer.SkillFinding> findings = analyzer.analyze("owner/repo", files);

        assertThat(findings).noneMatch(f -> f.skillName().equals("Layered Architecture"));
    }

    @Test
    void analyze_flywayMigrations_detectsDbMigration() {
        List<GithubRepositoryFile> files = List.of(
                pathOnly("src/main/resources/db/migration/V1__init.sql"));

        List<RepositoryFileAnalyzer.SkillFinding> findings = analyzer.analyze("owner/repo", files);

        assertThat(findings).anyMatch(f ->
                f.skillName().equals("DB Migration") && f.strength() == EvidenceStrength.STRONG);
    }

    @Test
    void analyze_openapiSpec_detectsApiDocumentation() {
        List<GithubRepositoryFile> files = List.of(pathOnly("docs/openapi.yaml"));

        List<RepositoryFileAnalyzer.SkillFinding> findings = analyzer.analyze("owner/repo", files);

        assertThat(findings).anyMatch(f ->
                f.skillName().equals("API Documentation") && f.strength() == EvidenceStrength.MODERATE);
    }

    @Test
    void analyze_plainRepo_returnsEmpty() {
        List<GithubRepositoryFile> files = List.of(
                pathOnly("README.md"), pathOnly("index.js"));

        assertThat(analyzer.analyze("owner/repo", files)).isEmpty();
    }
}

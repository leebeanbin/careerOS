package com.careeros.domain.github.service.analyzer;

import com.careeros.domain.candidate.entity.EvidenceStrength;
import com.careeros.domain.github.client.GithubRepositoryFile;
import com.careeros.domain.github.service.RepositoryFileAnalyzer;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

class DockerAnalyzerTest {

    private final DockerAnalyzer analyzer = new DockerAnalyzer();

    @Test
    void dockerfile_detectsDockerStrong() {
        GithubRepositoryFile file = new GithubRepositoryFile("Dockerfile", "FROM openjdk:17\nCOPY . .", "sha1");

        List<RepositoryFileAnalyzer.SkillFinding> findings = analyzer.analyze("owner/repo", List.of(file));

        assertThat(findings).hasSize(1);
        assertThat(findings.get(0).skillName()).isEqualTo("Docker");
        assertThat(findings.get(0).strength()).isEqualTo(EvidenceStrength.STRONG);
    }

    @Test
    void dockerCompose_detectsDockerAndDockerCompose() {
        GithubRepositoryFile file = new GithubRepositoryFile("docker-compose.yml", "version: '3'\nservices:", "sha2");

        List<RepositoryFileAnalyzer.SkillFinding> findings = analyzer.analyze("owner/repo", List.of(file));
        Map<String, EvidenceStrength> byName = findings.stream()
                .collect(Collectors.toMap(RepositoryFileAnalyzer.SkillFinding::skillName, RepositoryFileAnalyzer.SkillFinding::strength));

        assertThat(byName).containsKey("Docker");
        assertThat(byName).containsKey("Docker Compose");
        assertThat(byName.get("Docker")).isEqualTo(EvidenceStrength.STRONG);
        assertThat(byName.get("Docker Compose")).isEqualTo(EvidenceStrength.MODERATE);
    }

    @Test
    void noDockerFiles_returnsEmpty() {
        GithubRepositoryFile file = new GithubRepositoryFile("build.gradle", "dependencies {}", "sha3");

        assertThat(analyzer.analyze("owner/repo", List.of(file))).isEmpty();
    }

    @Test
    void bothDockerfileAndCompose_detectsBoth() {
        List<GithubRepositoryFile> files = List.of(
                new GithubRepositoryFile("Dockerfile", "FROM ubuntu", "sha4"),
                new GithubRepositoryFile("docker-compose.yml", "version: '3'", "sha5")
        );

        List<RepositoryFileAnalyzer.SkillFinding> findings = analyzer.analyze("owner/repo", files);
        List<String> skillNames = findings.stream().map(RepositoryFileAnalyzer.SkillFinding::skillName).toList();

        assertThat(skillNames).contains("Docker", "Docker Compose");
    }
}

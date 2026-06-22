package com.careeros.domain.github.service.analyzer;

import com.careeros.domain.candidate.entity.EvidenceStrength;
import com.careeros.domain.github.client.GithubRepositoryFile;
import com.careeros.domain.github.service.RepositoryFileAnalyzer;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

class DependencyAnalyzerTest {

    private final DependencyAnalyzer analyzer = new DependencyAnalyzer();

    @Test
    void buildGradle_detectsGradleAndSpringBoot() {
        String content = """
                plugins {
                    id 'org.springframework.boot' version '3.3.0'
                }
                dependencies {
                    implementation 'org.springframework.boot:spring-boot-starter-web'
                    implementation 'org.springframework.boot:spring-boot-starter-data-jpa'
                    implementation 'org.springframework.boot:spring-boot-starter-data-mongodb'
                }
                """;
        GithubRepositoryFile file = new GithubRepositoryFile("build.gradle", content, "sha1");

        List<RepositoryFileAnalyzer.SkillFinding> findings = analyzer.analyze("owner/repo", List.of(file));
        Map<String, EvidenceStrength> byName = findings.stream()
                .collect(Collectors.toMap(RepositoryFileAnalyzer.SkillFinding::skillName, RepositoryFileAnalyzer.SkillFinding::strength, (a, b) -> a));

        assertThat(byName).containsKey("Gradle");
        assertThat(byName).containsKey("Spring Boot");
        assertThat(byName).containsKey("JPA");
        assertThat(byName).containsKey("MongoDB");
        assertThat(byName.get("Gradle")).isEqualTo(EvidenceStrength.STRONG);
    }

    @Test
    void packageJson_detectsNodeAndReact() {
        String content = """
                {
                  "dependencies": {
                    "react": "^18.0.0",
                    "next": "^14.0.0",
                    "typescript": "^5.0.0"
                  }
                }
                """;
        GithubRepositoryFile file = new GithubRepositoryFile("package.json", content, "sha2");

        List<RepositoryFileAnalyzer.SkillFinding> findings = analyzer.analyze("owner/repo", List.of(file));
        List<String> skillNames = findings.stream().map(RepositoryFileAnalyzer.SkillFinding::skillName).toList();

        assertThat(skillNames).contains("Node.js", "React", "Next.js", "TypeScript");
    }

    @Test
    void requirementsTxt_detectsPythonAndFrameworks() {
        String content = """
                fastapi==0.104.0
                uvicorn==0.24.0
                pandas==2.1.0
                """;
        GithubRepositoryFile file = new GithubRepositoryFile("requirements.txt", content, "sha3");

        List<RepositoryFileAnalyzer.SkillFinding> findings = analyzer.analyze("owner/repo", List.of(file));
        List<String> skillNames = findings.stream().map(RepositoryFileAnalyzer.SkillFinding::skillName).toList();

        assertThat(skillNames).contains("Python", "FastAPI", "Pandas");
    }

    @Test
    void pomXml_detectsMavenAndSpringBoot() {
        String content = """
                <project>
                  <parent>
                    <artifactId>spring-boot-starter-parent</artifactId>
                  </parent>
                </project>
                """;
        GithubRepositoryFile file = new GithubRepositoryFile("pom.xml", content, "sha4");

        List<RepositoryFileAnalyzer.SkillFinding> findings = analyzer.analyze("owner/repo", List.of(file));
        List<String> skillNames = findings.stream().map(RepositoryFileAnalyzer.SkillFinding::skillName).toList();

        assertThat(skillNames).contains("Maven", "Spring Boot");
    }

    @Test
    void unknownFile_returnsEmpty() {
        GithubRepositoryFile file = new GithubRepositoryFile("README.md", "hello world", "sha5");
        assertThat(analyzer.analyze("owner/repo", List.of(file))).isEmpty();
    }
}

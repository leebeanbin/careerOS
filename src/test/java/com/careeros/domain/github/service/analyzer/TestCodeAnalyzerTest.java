package com.careeros.domain.github.service.analyzer;

import com.careeros.domain.candidate.entity.EvidenceStrength;
import com.careeros.domain.github.client.GithubRepositoryFile;
import com.careeros.domain.github.service.RepositoryFileAnalyzer;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class TestCodeAnalyzerTest {

    TestCodeAnalyzer analyzer = new TestCodeAnalyzer();

    @Test
    void analyze_srcTestPath_detectsTesting() {
        List<GithubRepositoryFile> files = List.of(
                new GithubRepositoryFile("src/test/java/ExampleTest.java", "class ExampleTest {}", "sha1")
        );

        List<RepositoryFileAnalyzer.SkillFinding> findings = analyzer.analyze("owner/repo", files);

        assertThat(findings).hasSize(1);
        assertThat(findings.get(0).skillName()).isEqualTo("Testing");
        assertThat(findings.get(0).strength()).isEqualTo(EvidenceStrength.STRONG);
    }

    @Test
    void analyze_underscoreTestsPath_detectsTesting() {
        List<GithubRepositoryFile> files = List.of(
                new GithubRepositoryFile("__tests__/app.test.js", "test('ok', () => {})", "sha2")
        );

        List<RepositoryFileAnalyzer.SkillFinding> findings = analyzer.analyze("owner/repo", files);

        assertThat(findings).hasSize(1);
        assertThat(findings.get(0).skillName()).isEqualTo("Testing");
    }

    @Test
    void analyze_noTestPaths_returnsEmpty() {
        List<GithubRepositoryFile> files = List.of(
                new GithubRepositoryFile("src/main/java/App.java", "class App {}", "sha3"),
                new GithubRepositoryFile("README.md", "# App", "sha4")
        );

        List<RepositoryFileAnalyzer.SkillFinding> findings = analyzer.analyze("owner/repo", files);

        assertThat(findings).isEmpty();
    }
}

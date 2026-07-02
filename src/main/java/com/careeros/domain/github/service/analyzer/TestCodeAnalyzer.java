package com.careeros.domain.github.service.analyzer;

import com.careeros.domain.candidate.entity.EvidenceStrength;
import com.careeros.domain.github.client.GithubRepositoryFile;
import com.careeros.domain.github.service.RepositoryFileAnalyzer;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Set;

@Component
public class TestCodeAnalyzer implements RepositoryFileAnalyzer {

    private static final Set<String> TEST_PATTERNS = Set.of(
            "src/test/", "__tests__/", "tests/", "spec/", "test/"
    );

    @Override
    public List<SkillFinding> analyze(String repositoryFullName, List<GithubRepositoryFile> files) {
        boolean hasTests = files.stream()
                .map(GithubRepositoryFile::path)
                .anyMatch(path -> TEST_PATTERNS.stream().anyMatch(path::contains));
        return hasTests ? List.of(new SkillFinding("Testing", EvidenceStrength.STRONG)) : List.of();
    }
}

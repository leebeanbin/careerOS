package com.careeros.domain.github.service.analyzer;

import com.careeros.domain.candidate.entity.EvidenceStrength;
import com.careeros.domain.github.client.GithubRepositoryFile;
import com.careeros.domain.github.service.RepositoryFileAnalyzer;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;
import java.util.Set;

@Component
public class TestCodeAnalyzer implements RepositoryFileAnalyzer {

    /** SkillGapAnalyzer keys EXECUTION_GAP detection on this exact name — keep in sync via this constant. */
    public static final String TESTING_SKILL = "Testing";

    // matched against whole directory segments, so "latest/" or "contest/" never trip it
    private static final Set<String> TEST_DIR_NAMES = Set.of("test", "tests", "__tests__", "spec", "specs");

    @Override
    public List<SkillFinding> analyze(String repositoryFullName, List<GithubRepositoryFile> files) {
        boolean hasTests = files.stream()
                .map(GithubRepositoryFile::path)
                .anyMatch(this::hasTestDirSegment);
        return hasTests ? List.of(new SkillFinding(TESTING_SKILL, EvidenceStrength.STRONG)) : List.of();
    }

    private boolean hasTestDirSegment(String path) {
        String[] segments = path.split("/");
        // directory segments only — exclude the filename itself
        return Arrays.stream(segments, 0, Math.max(0, segments.length - 1))
                .anyMatch(seg -> TEST_DIR_NAMES.contains(seg.toLowerCase()));
    }
}

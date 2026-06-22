package com.careeros.domain.github.service;

import com.careeros.domain.candidate.entity.EvidenceStrength;
import com.careeros.domain.github.client.GithubRepositoryFile;
import com.careeros.global.ai.AiStructuredExtractor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class AiGithubEvidenceExtractor implements RepositoryFileAnalyzer {

    private final AiStructuredExtractor aiExtractor;

    @Override
    public List<SkillFinding> analyze(String repositoryFullName, List<GithubRepositoryFile> files) {
        String readmeContent = files.stream()
                .filter(f -> "README.md".equalsIgnoreCase(f.path()))
                .map(GithubRepositoryFile::content)
                .filter(c -> c != null && !c.isBlank())
                .findFirst()
                .orElse(null);

        if (readmeContent == null) return List.of();

        log.debug("AI GitHub skill extraction: repo={}", repositoryFullName);
        return aiExtractor.extractGithubSkills(readmeContent).stream()
                .map(skill -> new SkillFinding(skill, EvidenceStrength.MODERATE))
                .toList();
    }
}

package com.careeros.domain.github.service;

import com.careeros.domain.candidate.entity.EvidenceStrength;
import com.careeros.domain.github.client.GithubRepositoryFile;
import com.careeros.global.ai.AiStructuredExtractor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Set;

@Component
@RequiredArgsConstructor
@Slf4j
public class AiGithubEvidenceExtractor implements RepositoryFileAnalyzer {

    private static final Set<String> CONFIG_FILES = Set.of(
            "build.gradle", "pom.xml", "package.json", "requirements.txt",
            "Dockerfile", "docker-compose.yml"
    );

    private final AiStructuredExtractor aiExtractor;

    @Override
    public List<SkillFinding> analyze(String repositoryFullName, List<GithubRepositoryFile> files) {
        String combinedContent = buildCombinedContent(files);
        if (combinedContent.isBlank()) return List.of();

        log.debug("AI GitHub skill extraction: repo={} files={}", repositoryFullName, files.size());
        List<String> skills = aiExtractor.extractGithubSkills(combinedContent);
        if (skills.isEmpty()) return List.of();

        // Determine strength per skill without extra AI calls
        String lowerCombined = combinedContent.toLowerCase();
        return skills.stream()
                .map(skill -> new SkillFinding(skill, inferStrength(skill, files, lowerCombined)))
                .toList();
    }

    private String buildCombinedContent(List<GithubRepositoryFile> files) {
        StringBuilder sb = new StringBuilder();
        for (GithubRepositoryFile file : files) {
            if (file.content() == null || file.content().isBlank()) continue;
            sb.append("=== ").append(file.path()).append(" ===\n");
            sb.append(file.content()).append("\n\n");
        }
        return sb.toString().strip();
    }

    private EvidenceStrength inferStrength(String skill, List<GithubRepositoryFile> files, String lowerCombined) {
        String lowerSkill = skill.toLowerCase();
        // Config files (build.gradle, Dockerfile, etc.) → MODERATE
        boolean inConfigFile = files.stream()
                .filter(f -> CONFIG_FILES.contains(f.path()) && f.content() != null)
                .anyMatch(f -> f.content().toLowerCase().contains(lowerSkill));
        if (inConfigFile) return EvidenceStrength.MODERATE;
        // README/workflow only → WEAK
        return EvidenceStrength.WEAK;
    }
}

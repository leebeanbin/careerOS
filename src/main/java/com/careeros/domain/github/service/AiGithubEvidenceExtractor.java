package com.careeros.domain.github.service;

import com.careeros.domain.candidate.entity.EvidenceStrength;
import com.careeros.domain.github.client.GithubRepositoryFile;
import com.careeros.global.ai.AiStructuredExtractor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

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
        String combinedContent = GithubFileContent.combine(files);
        if (combinedContent.isBlank()) return List.of();

        log.debug("AI GitHub skill extraction: repo={} files={}", repositoryFullName, files.size());
        List<String> skills = aiExtractor.extractGithubSkills(combinedContent);
        if (skills.isEmpty()) return List.of();

        List<String> loweredConfigContents = files.stream()
                .filter(f -> CONFIG_FILES.contains(f.path()) && f.content() != null)
                .map(f -> f.content().toLowerCase())
                .toList();
        return skills.stream()
                .map(skill -> new SkillFinding(skill, inferStrength(skill, loweredConfigContents)))
                .toList();
    }

    private EvidenceStrength inferStrength(String skill, List<String> loweredConfigContents) {
        // word-boundary match so "Go" doesn't hit "mongodb" or "category"
        Pattern word = Pattern.compile("\\b" + Pattern.quote(skill.toLowerCase()) + "\\b");
        boolean inConfigFile = loweredConfigContents.stream()
                .anyMatch(content -> word.matcher(content).find());
        // Config files (build.gradle, Dockerfile, etc.) → MODERATE; README/workflow only → WEAK
        return inConfigFile ? EvidenceStrength.MODERATE : EvidenceStrength.WEAK;
    }
}

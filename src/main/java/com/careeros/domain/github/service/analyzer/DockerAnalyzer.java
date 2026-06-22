package com.careeros.domain.github.service.analyzer;

import com.careeros.domain.candidate.entity.EvidenceStrength;
import com.careeros.domain.github.client.GithubRepositoryFile;
import com.careeros.domain.github.service.RepositoryFileAnalyzer;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
public class DockerAnalyzer implements RepositoryFileAnalyzer {

    @Override
    public List<SkillFinding> analyze(String repositoryFullName, List<GithubRepositoryFile> files) {
        List<SkillFinding> findings = new ArrayList<>();
        for (GithubRepositoryFile file : files) {
            if (file.path().equals("Dockerfile")) {
                findings.add(new SkillFinding("Docker", EvidenceStrength.STRONG));
            } else if (file.path().equals("docker-compose.yml") || file.path().equals("docker-compose.yaml")) {
                findings.add(new SkillFinding("Docker", EvidenceStrength.STRONG));
                findings.add(new SkillFinding("Docker Compose", EvidenceStrength.MODERATE));
            }
        }
        return findings;
    }
}

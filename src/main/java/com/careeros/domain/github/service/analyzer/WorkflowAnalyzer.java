package com.careeros.domain.github.service.analyzer;

import com.careeros.domain.candidate.entity.EvidenceStrength;
import com.careeros.domain.github.client.GithubRepositoryFile;
import com.careeros.domain.github.service.RepositoryFileAnalyzer;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
public class WorkflowAnalyzer implements RepositoryFileAnalyzer {

    @Override
    public List<SkillFinding> analyze(String repositoryFullName, List<GithubRepositoryFile> files) {
        List<SkillFinding> findings = new ArrayList<>();
        for (GithubRepositoryFile file : files) {
            String path = file.path();
            if (path.startsWith(".github/workflows/") && (path.endsWith(".yml") || path.endsWith(".yaml"))) {
                findings.add(new SkillFinding("GitHub Actions", EvidenceStrength.MODERATE));
                String content = file.content() != null ? file.content().toLowerCase() : "";
                if (content.contains("kubernetes") || content.contains("kubectl")) {
                    findings.add(new SkillFinding("Kubernetes", EvidenceStrength.MODERATE));
                }
                if (content.contains("aws") || content.contains("ecr") || content.contains("ecs")) {
                    findings.add(new SkillFinding("AWS", EvidenceStrength.MODERATE));
                }
            }
        }
        return findings;
    }
}

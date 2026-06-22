package com.careeros.domain.github.service.analyzer;

import com.careeros.domain.candidate.entity.EvidenceStrength;
import com.careeros.domain.github.client.GithubRepositoryFile;
import com.careeros.domain.github.service.RepositoryFileAnalyzer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Component
@Slf4j
public class ReadmeAnalyzer implements RepositoryFileAnalyzer {

    // Keyword-based skill detection from README (AI-assisted version is Phase 2)
    private static final Map<String, String> README_KEYWORDS = Map.of(
            "kubernetes", "Kubernetes",
            "terraform", "Terraform",
            "elasticsearch", "Elasticsearch",
            "prometheus", "Prometheus",
            "grafana", "Grafana",
            "rabbitmq", "RabbitMQ",
            "apache kafka", "Apache Kafka",
            "postgresql", "PostgreSQL"
    );

    @Override
    public List<SkillFinding> analyze(String repositoryFullName, List<GithubRepositoryFile> files) {
        List<SkillFinding> findings = new ArrayList<>();
        for (GithubRepositoryFile file : files) {
            if ("README.md".equalsIgnoreCase(file.path()) && file.content() != null) {
                String lower = file.content().toLowerCase();
                README_KEYWORDS.forEach((keyword, skill) -> {
                    if (lower.contains(keyword)) {
                        findings.add(new SkillFinding(skill, EvidenceStrength.WEAK));
                    }
                });
            }
        }
        return findings;
    }
}

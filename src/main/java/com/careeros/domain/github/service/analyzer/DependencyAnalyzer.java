package com.careeros.domain.github.service.analyzer;

import com.careeros.domain.candidate.entity.EvidenceStrength;
import com.careeros.domain.github.client.GithubRepositoryFile;
import com.careeros.domain.github.service.RepositoryFileAnalyzer;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Component
public class DependencyAnalyzer implements RepositoryFileAnalyzer {

    private static final Map<String, String> GRADLE_PATTERNS = Map.of(
            "spring-boot", "Spring Boot",
            "data-jpa", "JPA",
            "data-mongodb", "MongoDB",
            "data-redis", "Redis",
            "spring-security", "Spring Security",
            "querydsl", "QueryDSL",
            "flyway", "Flyway",
            "kafka", "Apache Kafka"
    );

    private static final Map<String, String> PACKAGE_JSON_PATTERNS = Map.of(
            "\"react\"", "React",
            "\"next\"", "Next.js",
            "\"vue\"", "Vue.js",
            "\"express\"", "Express.js",
            "\"typescript\"", "TypeScript",
            "\"jest\"", "Jest"
    );

    private static final Map<String, String> REQUIREMENTS_PATTERNS = Map.of(
            "django", "Django",
            "fastapi", "FastAPI",
            "flask", "Flask",
            "tensorflow", "TensorFlow",
            "torch", "PyTorch",
            "pandas", "Pandas",
            "scikit-learn", "scikit-learn"
    );

    @Override
    public List<SkillFinding> analyze(String repositoryFullName, List<GithubRepositoryFile> files) {
        List<SkillFinding> findings = new ArrayList<>();
        for (GithubRepositoryFile file : files) {
            findings.addAll(analyzeFile(file));
        }
        return findings;
    }

    private List<SkillFinding> analyzeFile(GithubRepositoryFile file) {
        String content = file.content() != null ? file.content().toLowerCase() : "";
        String path = file.path();
        List<SkillFinding> findings = new ArrayList<>();

        if (path.equals("build.gradle") || path.equals("build.gradle.kts")) {
            findings.add(strong("Gradle"));
            GRADLE_PATTERNS.forEach((key, skill) -> {
                if (content.contains(key)) findings.add(strong(skill));
            });
        } else if (path.equals("pom.xml")) {
            findings.add(strong("Maven"));
            if (content.contains("spring-boot")) findings.add(strong("Spring Boot"));
        } else if (path.equals("package.json")) {
            findings.add(strong("Node.js"));
            PACKAGE_JSON_PATTERNS.forEach((key, skill) -> {
                if (content.contains(key)) findings.add(strong(skill));
            });
        } else if (path.equals("requirements.txt")) {
            findings.add(strong("Python"));
            REQUIREMENTS_PATTERNS.forEach((key, skill) -> {
                if (content.contains(key)) findings.add(strong(skill));
            });
        }

        return findings;
    }

    private SkillFinding strong(String skill) {
        return new SkillFinding(skill, EvidenceStrength.STRONG);
    }
}

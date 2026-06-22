package com.careeros.domain.candidate.service;

import com.careeros.domain.candidate.entity.CandidateSkill;
import com.careeros.domain.candidate.entity.RoleFitProfile;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

@Component
public class RoleFitClassifier {

    private static final Map<String, List<String>> ROLE_SKILL_MAP = Map.of(
            "BACKEND_ENGINEER",   List.of("Java", "Spring Boot", "Spring", "Kotlin", "Go", "PostgreSQL", "MySQL", "Redis"),
            "FRONTEND_ENGINEER",  List.of("React", "Vue", "Next.js", "TypeScript", "JavaScript"),
            "FULLSTACK_ENGINEER", List.of("Java", "Spring Boot", "React", "TypeScript", "JavaScript"),
            "DATA_ENGINEER",      List.of("Python", "SQL", "Spark", "Kafka", "Airflow"),
            "ML_ENGINEER",        List.of("Python", "PyTorch", "TensorFlow", "Scikit-learn"),
            "DEVOPS_ENGINEER",    List.of("Docker", "Kubernetes", "AWS", "GCP", "Terraform"),
            "MOBILE_ENGINEER",    List.of("Kotlin", "Swift", "React Native", "Flutter")
    );

    public List<RoleFitProfile> classify(List<CandidateSkill> skills) {
        if (skills == null || skills.isEmpty()) return List.of();

        List<String> skillNames = skills.stream().map(CandidateSkill::getSkillName).toList();
        return ROLE_SKILL_MAP.entrySet().stream()
                .map(entry -> {
                    long matched = entry.getValue().stream()
                            .filter(s -> skillNames.stream().anyMatch(n -> n.equalsIgnoreCase(s)))
                            .count();
                    double score = (double) matched / entry.getValue().size();
                    return RoleFitProfile.of(entry.getKey(), score);
                })
                .filter(r -> r.getFitScore() > 0)
                .toList();
    }

    public String primaryRole(List<RoleFitProfile> profiles) {
        return profiles.stream()
                .max((a, b) -> Double.compare(a.getFitScore(), b.getFitScore()))
                .map(RoleFitProfile::getRoleCategory)
                .orElse("UNKNOWN");
    }
}

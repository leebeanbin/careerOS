package com.careeros.domain.candidate.service;

import com.careeros.domain.candidate.entity.CandidateSkill;
import com.careeros.domain.candidate.entity.RoleFitProfile;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

@Component
public class RoleFitClassifier {

    private static final Map<String, List<String>> ROLE_SKILL_MAP = Map.of(
            "백엔드", List.of("Java", "Spring Boot", "Spring", "PostgreSQL", "MySQL", "Redis"),
            "프론트엔드", List.of("React", "Vue", "TypeScript", "JavaScript", "CSS"),
            "풀스택", List.of("Java", "React", "TypeScript", "Spring Boot"),
            "데이터", List.of("Python", "SQL", "Spark", "Kafka", "Airflow")
    );

    public List<RoleFitProfile> classify(List<CandidateSkill> skills) {
        if (skills == null || skills.isEmpty()) return List.of();

        List<String> skillNames = skills.stream().map(CandidateSkill::getSkillName).toList();
        return ROLE_SKILL_MAP.entrySet().stream()
                .map(entry -> {
                    long matched = entry.getValue().stream()
                            .filter(s -> skillNames.stream().anyMatch(n -> n.equalsIgnoreCase(s)))
                            .count();
                    double score = entry.getValue().isEmpty() ? 0 :
                            (double) matched / entry.getValue().size();
                    return RoleFitProfile.of(entry.getKey(), score);
                })
                .filter(r -> r.getFitScore() > 0)
                .toList();
    }

    public String primaryRole(List<RoleFitProfile> profiles) {
        return profiles.stream()
                .max((a, b) -> Double.compare(a.getFitScore(), b.getFitScore()))
                .map(RoleFitProfile::getRoleCategory)
                .orElse(null);
    }
}

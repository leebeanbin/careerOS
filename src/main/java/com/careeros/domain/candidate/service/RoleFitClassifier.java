package com.careeros.domain.candidate.service;

import com.careeros.domain.candidate.entity.CandidateSkill;
import com.careeros.domain.candidate.entity.RoleFitProfile;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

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
        return classify(skills, null);
    }

    public List<RoleFitProfile> classify(List<CandidateSkill> skills, String targetRoleHint) {
        if (skills == null || skills.isEmpty()) return List.of();

        Set<String> skillNamesLower = skills.stream()
                .map(s -> s.getSkillName().toLowerCase())
                .collect(Collectors.toSet());
        String hintLower = targetRoleHint != null ? targetRoleHint.toLowerCase() : "";
        return ROLE_SKILL_MAP.entrySet().stream()
                .map(entry -> {
                    long matched = entry.getValue().stream()
                            .filter(s -> skillNamesLower.contains(s.toLowerCase()))
                            .count();
                    double score = (double) matched / entry.getValue().size();
                    if (!hintLower.isBlank() && hintMatchesRole(hintLower, entry.getKey())) {
                        score = Math.min(1.0, score + 0.2);
                    }
                    return RoleFitProfile.of(entry.getKey(), score);
                })
                .filter(r -> r.getFitScore() > 0)
                .toList();
    }

    // KOREAN_ROLE_ALIASES maps Korean role keywords to their English role category token
    private static final Map<String, String> KOREAN_ROLE_ALIASES = Map.of(
            "백엔드", "backend", "프론트엔드", "frontend", "풀스택", "fullstack",
            "데이터", "data", "머신러닝", "ml", "devops", "devops", "모바일", "mobile"
    );

    // "engineer" appears in every role key — matching on it would boost all roles
    private static final Set<String> GENERIC_TOKENS = Set.of("engineer", "developer");

    private boolean hintMatchesRole(String hintLower, String roleKey) {
        // Translate Korean keywords to English token first
        String normalized = hintLower;
        for (Map.Entry<String, String> alias : KOREAN_ROLE_ALIASES.entrySet()) {
            if (hintLower.contains(alias.getKey())) {
                normalized = normalized.replace(alias.getKey(), alias.getValue());
            }
        }
        Set<String> hintTokens = Set.of(normalized.split("[\\s_\\-]+"));
        String[] roleTokens = roleKey.toLowerCase().split("_");
        for (String token : roleTokens) {
            if (GENERIC_TOKENS.contains(token)) continue;
            if (hintTokens.contains(token) && token.length() > 1) return true;
        }
        return false;
    }

    public String primaryRole(List<RoleFitProfile> profiles) {
        return profiles.stream()
                .max((a, b) -> Double.compare(a.getFitScore(), b.getFitScore()))
                .map(RoleFitProfile::getRoleCategory)
                .orElse("UNKNOWN");
    }
}

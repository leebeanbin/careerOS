package com.careeros.domain.candidate.service;

import com.careeros.domain.candidate.entity.CandidateSkill;
import com.careeros.domain.candidate.entity.EvidenceSet;
import com.careeros.domain.candidate.entity.EvidenceStrength;
import com.careeros.domain.candidate.entity.RoleFitProfile;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class RoleFitClassifierTest {

    RoleFitClassifier classifier = new RoleFitClassifier();

    private CandidateSkill skill(String name) {
        return CandidateSkill.of(name, 0.8, EvidenceStrength.STRONG, EvidenceSet.of(List.of()));
    }

    private double scoreOf(List<RoleFitProfile> profiles, String roleCategory) {
        return profiles.stream()
                .filter(p -> p.getRoleCategory().equals(roleCategory))
                .findFirst()
                .map(RoleFitProfile::getFitScore)
                .orElse(0.0);
    }

    @Test
    void classify_backendSkills_returnsBackendProfile() {
        List<RoleFitProfile> profiles = classifier.classify(
                List.of(skill("Java"), skill("Spring Boot"), skill("PostgreSQL")));

        assertThat(scoreOf(profiles, "BACKEND_ENGINEER")).isGreaterThan(0.0);
    }

    @Test
    void classify_withTargetRoleHint_boostsMatchingRole() {
        List<CandidateSkill> skills = List.of(skill("Java"), skill("Spring Boot"));

        double withoutHint = scoreOf(classifier.classify(skills, null), "BACKEND_ENGINEER");
        double withHint = scoreOf(classifier.classify(skills, "Backend Engineer"), "BACKEND_ENGINEER");

        assertThat(withHint).isEqualTo(Math.min(1.0, withoutHint + 0.2));
    }

    @Test
    void classify_koreanHint_boostsBackendRole() {
        List<CandidateSkill> skills = List.of(skill("Java"), skill("Spring Boot"));

        double withoutHint = scoreOf(classifier.classify(skills, null), "BACKEND_ENGINEER");
        double withHint = scoreOf(classifier.classify(skills, "백엔드 개발자"), "BACKEND_ENGINEER");

        assertThat(withHint).isGreaterThan(withoutHint);
    }

    @Test
    void classify_hintDoesNotBoostUnrelatedRoles() {
        List<CandidateSkill> skills = List.of(skill("Java"), skill("React"));

        double frontendNoHint = scoreOf(classifier.classify(skills, null), "FRONTEND_ENGINEER");
        double frontendWithBackendHint = scoreOf(classifier.classify(skills, "Backend Engineer"), "FRONTEND_ENGINEER");

        assertThat(frontendWithBackendHint).isEqualTo(frontendNoHint);
    }

    @Test
    void classify_scoreCappedAtOne() {
        // All 8 backend skills matched → base score 1.0; hint must not exceed 1.0
        List<CandidateSkill> skills = List.of(
                skill("Java"), skill("Spring Boot"), skill("Spring"), skill("Kotlin"),
                skill("Go"), skill("PostgreSQL"), skill("MySQL"), skill("Redis"));

        double score = scoreOf(classifier.classify(skills, "Backend Engineer"), "BACKEND_ENGINEER");

        assertThat(score).isEqualTo(1.0);
    }

    @Test
    void classify_emptySkills_returnsEmpty() {
        assertThat(classifier.classify(List.of(), "Backend Engineer")).isEmpty();
    }

    @Test
    void primaryRole_picksHighestFit() {
        List<RoleFitProfile> profiles = List.of(
                RoleFitProfile.of("BACKEND_ENGINEER", 0.9),
                RoleFitProfile.of("FRONTEND_ENGINEER", 0.4));

        assertThat(classifier.primaryRole(profiles)).isEqualTo("BACKEND_ENGINEER");
    }
}

package com.careeros.domain.match.service;

import com.careeros.domain.candidate.entity.*;
import com.careeros.domain.job.entity.*;
import com.careeros.domain.match.entity.ScoreBreakdown;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class MatchCalculatorTest {

    MatchCalculator calculator = new MatchCalculator();

    private CandidateSkill skill(String name, EvidenceStrength strength) {
        return CandidateSkill.of(name, 0.8, strength, EvidenceSet.of(List.of()));
    }

    private CandidateGraph graph(List<CandidateSkill> skills, List<RoleFitProfile> roleFits) {
        CandidateGraph g = CandidateGraph.empty(1L);
        g.applyAnalysis(skills, List.of(), roleFits, "BACKEND_ENGINEER");
        setUpdatedAt(g, LocalDateTime.now());
        return g;
    }

    private Job job(String roleCategory, String remoteType, String employmentType,
                    List<JobSkill> required, List<JobSkill> preferred) {
        return Job.create("raw-1", JobSource.GREENHOUSE, "src-1",
                "https://src", "https://apply",
                "Backend Engineer", "Corp", "desc",
                RoleCategory.valueOf(roleCategory),
                "US",
                RemoteType.valueOf(remoteType),
                EmploymentType.valueOf(employmentType),
                ExperienceLevel.MID,
                required, preferred);
    }

    @Test
    void skillScore_perfectMatch_returns100() {
        CandidateGraph g = graph(
                List.of(skill("Java", EvidenceStrength.STRONG), skill("Spring Boot", EvidenceStrength.STRONG)),
                List.of());
        Job j = job("BACKEND_ENGINEER", "REMOTE", "FULL_TIME",
                List.of(JobSkill.required("Java"), JobSkill.required("Spring Boot")), List.of());

        ScoreBreakdown b = calculator.calculate(g, j, CandidatePreference.defaultPreference(1L));

        assertThat(b.getSkillScore()).isEqualTo(100.0);
    }

    @Test
    void skillScore_noMatchingSkills_returns0() {
        CandidateGraph g = graph(List.of(skill("Python", EvidenceStrength.WEAK)), List.of());
        Job j = job("BACKEND_ENGINEER", "REMOTE", "FULL_TIME",
                List.of(JobSkill.required("Java"), JobSkill.required("Spring Boot")), List.of());

        ScoreBreakdown b = calculator.calculate(g, j, CandidatePreference.defaultPreference(1L));

        assertThat(b.getSkillScore()).isEqualTo(0.0);
    }

    @Test
    void evidenceScore_strongEvidence_highScore() {
        CandidateGraph g = graph(List.of(skill("Java", EvidenceStrength.STRONG)), List.of());
        Job j = job("BACKEND_ENGINEER", "REMOTE", "FULL_TIME",
                List.of(JobSkill.required("Java")), List.of());

        ScoreBreakdown b = calculator.calculate(g, j, CandidatePreference.defaultPreference(1L));

        assertThat(b.getEvidenceScore()).isEqualTo(100.0);
    }

    @Test
    void evidenceScore_weakEvidence_lowerScore() {
        CandidateGraph g = graph(List.of(skill("Java", EvidenceStrength.WEAK)), List.of());
        Job j = job("BACKEND_ENGINEER", "REMOTE", "FULL_TIME",
                List.of(JobSkill.required("Java")), List.of());

        ScoreBreakdown b = calculator.calculate(g, j, CandidatePreference.defaultPreference(1L));

        assertThat(b.getEvidenceScore()).isEqualTo(30.0);
    }

    @Test
    void roleScore_matchingRole_highScore() {
        CandidateGraph g = graph(List.of(),
                List.of(RoleFitProfile.of("BACKEND_ENGINEER", 0.9)));
        Job j = job("BACKEND_ENGINEER", "REMOTE", "FULL_TIME", List.of(), List.of());

        ScoreBreakdown b = calculator.calculate(g, j, CandidatePreference.defaultPreference(1L));

        assertThat(b.getRoleScore()).isEqualTo(90.0);
    }

    @Test
    void preferenceScore_matchesPreference_returns100() {
        CandidatePreference pref = CandidatePreference.defaultPreference(1L);
        pref.update(List.of("US"), List.of("FULL_TIME"), List.of("REMOTE"), List.of());

        CandidateGraph g = graph(List.of(), List.of());
        Job j = job("BACKEND_ENGINEER", "REMOTE", "FULL_TIME", List.of(), List.of());

        ScoreBreakdown b = calculator.calculate(g, j, pref);

        assertThat(b.getPreferenceScore()).isEqualTo(100.0);
    }

    @Test
    void preferenceScore_mismatch_returnsLower() {
        CandidatePreference pref = CandidatePreference.defaultPreference(1L);
        pref.update(List.of("KR"), List.of("FULL_TIME"), List.of("REMOTE"), List.of());

        CandidateGraph g = graph(List.of(), List.of());
        Job j = job("BACKEND_ENGINEER", "ON_SITE", "FULL_TIME", List.of(), List.of());

        ScoreBreakdown b = calculator.calculate(g, j, pref);

        assertThat(b.getPreferenceScore()).isLessThan(100.0);
    }

    @Test
    void preferenceScore_roleCategoryMismatch_returnsLower() {
        CandidatePreference pref = CandidatePreference.defaultPreference(1L);
        pref.update(List.of(), List.of(), List.of(), List.of("FRONTEND_ENGINEER"));

        CandidateGraph g = graph(List.of(), List.of());
        Job j = job("BACKEND_ENGINEER", "REMOTE", "FULL_TIME", List.of(), List.of());

        ScoreBreakdown b = calculator.calculate(g, j, pref);

        assertThat(b.getPreferenceScore()).isEqualTo(0.0);
    }

    @Test
    void preferenceScore_roleCategoryMatches_returns100() {
        CandidatePreference pref = CandidatePreference.defaultPreference(1L);
        pref.update(List.of(), List.of(), List.of(), List.of("BACKEND_ENGINEER"));

        CandidateGraph g = graph(List.of(), List.of());
        Job j = job("BACKEND_ENGINEER", "REMOTE", "FULL_TIME", List.of(), List.of());

        ScoreBreakdown b = calculator.calculate(g, j, pref);

        assertThat(b.getPreferenceScore()).isEqualTo(100.0);
    }

    @Test
    void total_weightedFormula_isCorrect() {
        CandidateGraph g = graph(
                List.of(skill("Java", EvidenceStrength.STRONG)),
                List.of(RoleFitProfile.of("BACKEND_ENGINEER", 1.0)));
        setUpdatedAt(g, LocalDateTime.now());
        Job j = job("BACKEND_ENGINEER", "REMOTE", "FULL_TIME",
                List.of(JobSkill.required("Java")), List.of());
        CandidatePreference pref = CandidatePreference.defaultPreference(1L);

        ScoreBreakdown b = calculator.calculate(g, j, pref);

        // 100*0.45 + 100*0.25 + 100*0.15 + 100*0.10 + 100*0.05 = 100
        assertThat(b.getTotal()).isEqualTo(100.0);
    }

    @Test
    void strongMatch_threshold70_setsStatus() {
        CandidateGraph g = graph(
                List.of(skill("Java", EvidenceStrength.STRONG)),
                List.of(RoleFitProfile.of("BACKEND_ENGINEER", 0.9)));
        Job j = job("BACKEND_ENGINEER", "REMOTE", "FULL_TIME",
                List.of(JobSkill.required("Java")), List.of());

        ScoreBreakdown b = calculator.calculate(g, j, CandidatePreference.defaultPreference(1L));

        com.careeros.domain.match.entity.Match match = com.careeros.domain.match.entity.Match.pending(1L, "job-1");
        match.applyScore(b, null, g.getVersion());
        assertThat(match.isStrongMatch()).isTrue();
    }

    private void setUpdatedAt(CandidateGraph g, LocalDateTime dt) {
        try {
            Field f = CandidateGraph.class.getDeclaredField("updatedAt");
            f.setAccessible(true);
            f.set(g, dt);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}

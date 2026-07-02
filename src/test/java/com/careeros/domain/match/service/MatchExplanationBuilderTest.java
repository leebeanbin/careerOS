package com.careeros.domain.match.service;

import com.careeros.domain.candidate.entity.*;
import com.careeros.domain.job.entity.*;
import com.careeros.domain.match.entity.MatchExplanation;
import com.careeros.domain.match.entity.ScoreBreakdown;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class MatchExplanationBuilderTest {

    MatchExplanationBuilder builder = new MatchExplanationBuilder();

    private CandidateGraph graph(String... skillNames) {
        CandidateGraph g = CandidateGraph.empty(1L);
        List<CandidateSkill> skills = java.util.Arrays.stream(skillNames)
                .map(n -> CandidateSkill.of(n, 0.8, EvidenceStrength.STRONG, EvidenceSet.of(List.of())))
                .toList();
        g.applyAnalysis(skills, List.of(), List.of(), "BACKEND_ENGINEER");
        return g;
    }

    private Job job(String remoteType, String employmentType, List<JobSkill> required) {
        return Job.create("raw-1", JobSource.GREENHOUSE, "src-1",
                "https://src", "https://apply",
                "Backend Engineer", "Corp", "desc",
                RoleCategory.BACKEND_ENGINEER, "US",
                RemoteType.valueOf(remoteType),
                EmploymentType.valueOf(employmentType),
                ExperienceLevel.MID,
                required, List.of());
    }

    private ScoreBreakdown breakdown() {
        return ScoreBreakdown.of(80, 80, 80, 80, 80);
    }

    @Test
    void build_matchedAndMissingSkills_separated() {
        CandidateGraph g = graph("Java", "Spring Boot");
        Job j = job("REMOTE", "FULL_TIME",
                List.of(JobSkill.required("Java"), JobSkill.required("Kubernetes")));

        MatchExplanation e = builder.build(g, j, CandidatePreference.defaultPreference(1L), breakdown());

        assertThat(e.getMatchedSkills()).containsExactly("Java");
        assertThat(e.getMissingSkills()).containsExactly("Kubernetes");
    }

    @Test
    void build_employmentTypeMismatch_includedInMismatches() {
        CandidatePreference pref = CandidatePreference.defaultPreference(1L);
        pref.update(List.of(), List.of("FULL_TIME"), List.of(), List.of());

        MatchExplanation e = builder.build(graph("Java"), job("REMOTE", "CONTRACT", List.of()),
                pref, breakdown());

        assertThat(e.getPreferenceMismatches()).anyMatch(m -> m.contains("고용 형태"));
    }

    @Test
    void build_employmentTypeMatches_noMismatch() {
        CandidatePreference pref = CandidatePreference.defaultPreference(1L);
        pref.update(List.of(), List.of("FULL_TIME"), List.of(), List.of());

        MatchExplanation e = builder.build(graph("Java"), job("REMOTE", "FULL_TIME", List.of()),
                pref, breakdown());

        assertThat(e.getPreferenceMismatches()).noneMatch(m -> m.contains("고용 형태"));
    }

    @Test
    void build_remoteTypeMismatch_includedInMismatches() {
        CandidatePreference pref = CandidatePreference.defaultPreference(1L);
        pref.update(List.of(), List.of(), List.of("REMOTE"), List.of());

        MatchExplanation e = builder.build(graph("Java"), job("ON_SITE", "FULL_TIME", List.of()),
                pref, breakdown());

        assertThat(e.getPreferenceMismatches()).anyMatch(m -> m.contains("원격 근무 형태"));
    }

    @Test
    void build_nullPreference_noMismatches() {
        MatchExplanation e = builder.build(graph("Java"), job("REMOTE", "FULL_TIME", List.of()),
                null, breakdown());

        assertThat(e.getPreferenceMismatches()).isEmpty();
    }
}

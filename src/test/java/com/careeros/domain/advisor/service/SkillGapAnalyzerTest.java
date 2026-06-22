package com.careeros.domain.advisor.service;

import com.careeros.domain.advisor.entity.SkillGap;
import com.careeros.domain.candidate.entity.*;
import com.careeros.domain.match.entity.Match;
import com.careeros.domain.match.entity.MatchExplanation;
import com.careeros.domain.match.entity.ScoreBreakdown;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SkillGapAnalyzerTest {

    SkillGapAnalyzer analyzer = new SkillGapAnalyzer();

    private CandidateGraph graphWithSkills(String... skillNames) {
        List<CandidateSkill> skills = java.util.Arrays.stream(skillNames)
                .map(n -> CandidateSkill.of(n, 0.8, EvidenceStrength.STRONG, EvidenceSet.of(List.of())))
                .toList();
        CandidateGraph g = CandidateGraph.empty(1L);
        g.applyAnalysis(skills, List.of(), List.of(), "BACKEND_ENGINEER");
        return g;
    }

    private Match matchWithMissingSkills(List<String> missing) {
        Match m = Match.pending(1L, "job-1");
        ScoreBreakdown bd = ScoreBreakdown.of(70, 70, 70, 100, 100);
        MatchExplanation exp = MatchExplanation.deterministic("Good match", List.of(), missing, List.of());
        m.applyScore(bd, exp, 1);
        return m;
    }

    @Test
    void analyze_missingSkillsAcrossMatches_rankedByFrequency() {
        CandidateGraph graph = graphWithSkills("Java", "Spring Boot");

        Match m1 = matchWithMissingSkills(List.of("Kubernetes", "Redis"));
        Match m2 = matchWithMissingSkills(List.of("Kubernetes", "PostgreSQL"));
        Match m3 = matchWithMissingSkills(List.of("Kubernetes"));

        List<SkillGap> gaps = analyzer.analyze(graph, List.of(m1, m2, m3));

        assertThat(gaps).isNotEmpty();
        assertThat(gaps.get(0).getSkillName()).isEqualTo("Kubernetes");
        assertThat(gaps.get(0).getPriority()).isEqualTo(3);
    }

    @Test
    void analyze_candidateAlreadyHasSkill_notInGap() {
        CandidateGraph graph = graphWithSkills("Java", "Kubernetes");

        Match m1 = matchWithMissingSkills(List.of("Kubernetes", "Redis"));

        List<SkillGap> gaps = analyzer.analyze(graph, List.of(m1));

        assertThat(gaps).noneMatch(g -> g.getSkillName().equalsIgnoreCase("Kubernetes"));
    }

    @Test
    void analyze_noMissingSkills_returnsEmpty() {
        CandidateGraph graph = graphWithSkills("Java");
        Match m = matchWithMissingSkills(List.of());

        List<SkillGap> gaps = analyzer.analyze(graph, List.of(m));

        assertThat(gaps).isEmpty();
    }

    @Test
    void topPriority_limitsResult() {
        List<SkillGap> gaps = List.of(
                SkillGap.of("A", 5, "r"),
                SkillGap.of("B", 4, "r"),
                SkillGap.of("C", 3, "r"),
                SkillGap.of("D", 2, "r"),
                SkillGap.of("E", 1, "r")
        );

        List<SkillGap> top3 = analyzer.topPriority(gaps, 3);

        assertThat(top3).hasSize(3);
        assertThat(top3.get(0).getSkillName()).isEqualTo("A");
    }

    @Test
    void analyze_matchWithNullExplanation_skipped() {
        CandidateGraph graph = graphWithSkills("Java");
        Match m = Match.pending(1L, "job-no-explanation");

        List<SkillGap> gaps = analyzer.analyze(graph, List.of(m));

        assertThat(gaps).isEmpty();
    }
}

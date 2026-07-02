package com.careeros.domain.advisor.service;

import com.careeros.domain.advisor.entity.GapType;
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

    @Test
    void analyze_skillMissing3OrMoreJobs_classifiedAsMarketGap() {
        CandidateGraph graph = graphWithSkills("Java");
        List<Match> matches = List.of(
                matchWithMissingSkills(List.of("Kubernetes")),
                matchWithMissingSkills(List.of("Kubernetes")),
                matchWithMissingSkills(List.of("Kubernetes"))
        );

        List<SkillGap> gaps = analyzer.analyze(graph, matches);

        SkillGap k8s = gaps.stream().filter(g -> g.getSkillName().equals("Kubernetes")).findFirst().orElseThrow();
        assertThat(k8s.getGapTypeOrDefault()).isEqualTo(GapType.MARKET_GAP);
    }

    @Test
    void analyze_skillMissingFewerJobs_classifiedAsSkillGap() {
        CandidateGraph graph = graphWithSkills("Java");
        List<Match> matches = List.of(
                matchWithMissingSkills(List.of("Redis")),
                matchWithMissingSkills(List.of("Redis"))
        );

        List<SkillGap> gaps = analyzer.analyze(graph, matches);

        SkillGap redis = gaps.stream().filter(g -> g.getSkillName().equals("Redis")).findFirst().orElseThrow();
        assertThat(redis.getGapTypeOrDefault()).isEqualTo(GapType.SKILL_GAP);
    }

    @Test
    void analyze_resumeOnlySkill_classifiedAsEvidenceGap() {
        SkillEvidence resumeEvidence = SkillEvidence.fromResume("at Company (2023)", EvidenceStrength.MODERATE);
        CandidateSkill resumeOnlySkill = CandidateSkill.of("Redis", 0.7, EvidenceStrength.MODERATE,
                EvidenceSet.of(List.of(resumeEvidence)));
        CandidateGraph graph = CandidateGraph.empty(1L);
        graph.applyAnalysis(List.of(resumeOnlySkill), List.of(), List.of(), "BACKEND_ENGINEER");

        List<SkillGap> gaps = analyzer.analyze(graph, List.of());

        assertThat(gaps).anyMatch(g -> g.getSkillName().equals("Redis") &&
                g.getGapTypeOrDefault() == GapType.EVIDENCE_GAP);
    }

    @Test
    void analyze_githubWeakOnly_classifiedAsDepthGap() {
        SkillEvidence weakGithub = SkillEvidence.fromGithub("my-repo", EvidenceStrength.WEAK);
        CandidateSkill weakSkill = CandidateSkill.of("Kubernetes", 0.6, EvidenceStrength.WEAK,
                EvidenceSet.of(List.of(weakGithub)));
        CandidateGraph graph = CandidateGraph.empty(1L);
        graph.applyAnalysis(List.of(weakSkill), List.of(), List.of(), "DEVOPS_ENGINEER");

        List<SkillGap> gaps = analyzer.analyze(graph, List.of());

        assertThat(gaps).anyMatch(g -> g.getSkillName().equals("Kubernetes") &&
                g.getGapTypeOrDefault() == GapType.DEPTH_GAP);
    }

    @Test
    void analyze_githubConnectedWithoutTestEvidence_addsExecutionAndDocumentationGaps() {
        SkillEvidence github = SkillEvidence.fromGithub("my-repo", EvidenceStrength.STRONG);
        CandidateSkill javaSkill = CandidateSkill.of("Java", 0.8, EvidenceStrength.STRONG,
                EvidenceSet.of(List.of(github)));
        CandidateGraph graph = CandidateGraph.empty(1L);
        graph.applyAnalysis(List.of(javaSkill), List.of(), List.of(), "BACKEND_ENGINEER");

        List<SkillGap> gaps = analyzer.analyze(graph, List.of());

        assertThat(gaps).anyMatch(g -> g.getSkillName().equals("Testing") &&
                g.getGapTypeOrDefault() == GapType.EXECUTION_GAP);
        assertThat(gaps).anyMatch(g -> g.getSkillName().equals("API Documentation") &&
                g.getGapTypeOrDefault() == GapType.DOCUMENTATION_GAP);
    }

    @Test
    void analyze_githubConnectedWithTestEvidence_noExecutionGap() {
        SkillEvidence github = SkillEvidence.fromGithub("my-repo", EvidenceStrength.STRONG);
        CandidateSkill testing = CandidateSkill.of("Testing", 0.8, EvidenceStrength.STRONG,
                EvidenceSet.of(List.of(github)));
        CandidateGraph graph = CandidateGraph.empty(1L);
        graph.applyAnalysis(List.of(testing), List.of(), List.of(), "BACKEND_ENGINEER");

        List<SkillGap> gaps = analyzer.analyze(graph, List.of());

        assertThat(gaps).noneMatch(g -> g.getGapTypeOrDefault() == GapType.EXECUTION_GAP);
    }

    @Test
    void analyze_resumeOnlyProfile_noStructuralGaps() {
        // No GitHub connection — absence of test evidence proves nothing
        SkillEvidence resume = SkillEvidence.fromResume("excerpt", EvidenceStrength.MODERATE);
        CandidateSkill javaSkill = CandidateSkill.of("Java", 0.8, EvidenceStrength.MODERATE,
                EvidenceSet.of(List.of(resume)));
        CandidateGraph graph = CandidateGraph.empty(1L);
        graph.applyAnalysis(List.of(javaSkill), List.of(), List.of(), "BACKEND_ENGINEER");

        List<SkillGap> gaps = analyzer.analyze(graph, List.of());

        assertThat(gaps).noneMatch(g -> g.getGapTypeOrDefault() == GapType.EXECUTION_GAP
                || g.getGapTypeOrDefault() == GapType.DOCUMENTATION_GAP);
    }
}

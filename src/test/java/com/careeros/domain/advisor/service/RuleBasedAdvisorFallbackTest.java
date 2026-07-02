package com.careeros.domain.advisor.service;

import com.careeros.domain.advisor.entity.*;
import com.careeros.domain.candidate.entity.CandidateGraph;
import com.careeros.domain.candidate.entity.CandidateSkill;
import com.careeros.domain.candidate.entity.EvidenceStrength;
import com.careeros.domain.job.repository.JobRepository;
import com.careeros.domain.match.repository.MatchRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RuleBasedAdvisorFallbackTest {

    @Mock MatchRepository matchRepository;
    @Mock JobRepository jobRepository;
    @Mock SkillGapAnalyzer skillGapAnalyzer;
    @InjectMocks RuleBasedAdvisorFallback fallback;

    @Test
    void populate_noMatches_completesReportWithEmptyRecommendations() {
        CandidateGraph graph = CandidateGraph.empty(1L);
        AdvisorReport report = AdvisorReport.generating(1L, "MANUAL");
        when(matchRepository.findByUserId(1L)).thenReturn(List.of());
        when(skillGapAnalyzer.analyze(any(), any())).thenReturn(List.of());
        when(skillGapAnalyzer.topPriority(any(), anyInt())).thenReturn(List.of());

        fallback.populate(report, graph, 1L);

        assertThat(report.getStatus()).isEqualTo(ReportStatus.READY);
        assertThat(report.getRecommendedJobs()).isEmpty();
        assertThat(report.getReportType()).isEqualTo(ReportType.RULE_BASED);
    }

    @Test
    void populate_withPrimaryRole_usesRoleInHeadline() {
        CandidateGraph graph = CandidateGraph.empty(1L);
        graph.applyAnalysis(
                List.of(CandidateSkill.of("Java", 0.9, EvidenceStrength.STRONG, null)),
                List.of(), List.of(), "백엔드 엔지니어");
        AdvisorReport report = AdvisorReport.generating(1L, "MANUAL");
        when(matchRepository.findByUserId(1L)).thenReturn(List.of());
        when(skillGapAnalyzer.analyze(any(), any())).thenReturn(List.of());
        when(skillGapAnalyzer.topPriority(any(), anyInt())).thenReturn(List.of());

        fallback.populate(report, graph, 1L);

        assertThat(report.getHeadline()).contains("백엔드 엔지니어");
    }

    @Test
    void populate_withSkillGaps_createsNextActions() {
        CandidateGraph graph = CandidateGraph.empty(1L);
        AdvisorReport report = AdvisorReport.generating(1L, "MANUAL");
        SkillGap gap = SkillGap.of("Kubernetes", 3, "가장 부족한 스킬");
        when(matchRepository.findByUserId(1L)).thenReturn(List.of());
        when(skillGapAnalyzer.analyze(any(), any())).thenReturn(List.of(gap));
        when(skillGapAnalyzer.topPriority(any(), anyInt())).thenReturn(List.of(gap));

        fallback.populate(report, graph, 1L);

        assertThat(report.getNextActions()).hasSize(1);
        assertThat(report.getNextActions().get(0).getSkillName()).isEqualTo("Kubernetes");
    }

    @Test
    void populate_gapTypes_produceDistinctActionMessages() {
        CandidateGraph graph = CandidateGraph.empty(1L);
        AdvisorReport report = AdvisorReport.generating(1L, "MANUAL");
        List<SkillGap> gaps = List.of(
                SkillGap.of("Redis", 2, "이력서 주장만", GapType.EVIDENCE_GAP),
                SkillGap.of("Kafka", 1, "언급만 존재", GapType.DEPTH_GAP),
                SkillGap.of("Kubernetes", 4, "시장 핵심 요구", GapType.MARKET_GAP));
        when(matchRepository.findByUserId(1L)).thenReturn(List.of());
        when(skillGapAnalyzer.analyze(any(), any())).thenReturn(gaps);
        when(skillGapAnalyzer.topPriority(any(), anyInt())).thenReturn(gaps);

        fallback.populate(report, graph, 1L);

        List<NextAction> actions = report.getNextActions();
        assertThat(actions).hasSize(3);
        assertThat(actions.get(0).getDescription()).contains("GitHub에 공개");
        assertThat(actions.get(1).getDescription()).contains("깊이를 증명");
        assertThat(actions.get(2).getDescription()).contains("핵심 요구사항");
    }
}

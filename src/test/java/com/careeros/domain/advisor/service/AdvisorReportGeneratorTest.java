package com.careeros.domain.advisor.service;

import com.careeros.domain.advisor.entity.AdvisorReport;
import com.careeros.domain.advisor.entity.GapType;
import com.careeros.domain.advisor.repository.GapRankerSampleRepository;
import com.careeros.domain.candidate.entity.CandidateGraph;
import com.careeros.domain.github.repository.GithubRepositoryAnalysisRepository;
import com.careeros.domain.job.repository.JobRepository;
import com.careeros.domain.match.repository.MatchRepository;
import com.careeros.global.ai.AdvisorReportPayload;
import com.careeros.global.ai.AiStructuredExtractor;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdvisorReportGeneratorTest {

    @Mock AiStructuredExtractor aiExtractor;
    @Mock MatchRepository matchRepository;
    @Mock JobRepository jobRepository;
    @Mock GithubRepositoryAnalysisRepository githubAnalysisRepository;
    @Mock GapRankerSampleRepository gapRankerSampleRepository;
    @Mock AdvisorFewShotMemoryService fewShotMemoryService;

    private AdvisorReportGenerator generator() {
        // real SkillGapAnalyzer — it is pure and provides the rule baseline
        return new AdvisorReportGenerator(aiExtractor, matchRepository, jobRepository,
                githubAnalysisRepository, gapRankerSampleRepository,
                new SkillGapAnalyzer(), fewShotMemoryService, new ObjectMapper());
    }

    @Test
    void tryGenerate_payloadWithGeneration_mapsSuggestionsAndRoadmap() {
        AdvisorReportPayload payload = new AdvisorReportPayload(
                "헤드라인", "요약",
                List.of(),
                List.of(new AdvisorReportPayload.SkillGapItem("Kubernetes", 1, "미보유", "MARKET_GAP")),
                List.of(),
                // number 40 exists in the current sentence → grounded, passes hallucination check
                List.of(new AdvisorReportPayload.ResumeSuggestionItem(
                        "workExperience", "Redis로 응답시간 40% 개선", "Redis 캐싱(cache-aside)으로 응답시간 40% 개선", "설계 근거 보강")),
                List.of(new AdvisorReportPayload.RoadmapWeekItem(1, "K8s 기초", List.of("minikube 구성"))));
        when(aiExtractor.generateAdvisorReport(any(), any())).thenReturn(payload);
        when(matchRepository.findVisibleByUserId(1L)).thenReturn(List.of());
        when(jobRepository.findByIds(any())).thenReturn(List.of());
        when(githubAnalysisRepository.findAllByUserId(1L)).thenReturn(List.of());

        AdvisorReport report = AdvisorReport.generating(1L, "MANUAL");
        boolean ok = generator().tryGenerate(report, CandidateGraph.empty(1L), 1L, null);

        assertThat(ok).isTrue();
        assertThat(report.getResumeSuggestions()).hasSize(1);
        assertThat(report.getResumeSuggestions().get(0).improved()).contains("40%");
        assertThat(report.getLearningRoadmap()).hasSize(1);
        assertThat(report.getLearningRoadmap().get(0).week()).isEqualTo(1);
        assertThat(report.getMissingSkills().get(0).getGapTypeOrDefault()).isEqualTo(GapType.MARKET_GAP);
    }

    @Test
    void tryGenerate_suggestionWithInventedNumbers_droppedByHallucinationCheck() {
        AdvisorReportPayload payload = new AdvisorReportPayload(
                "헤드라인", "요약", List.of(), List.of(), List.of(),
                List.of(
                        // "70%" appears nowhere in the profile → hallucinated, must be dropped
                        new AdvisorReportPayload.ResumeSuggestionItem(
                                "workExperience", "Redis 사용", "Redis 캐싱으로 응답시간 70% 개선", "수치 보강"),
                        // no numbers at all → safe, must be kept
                        new AdvisorReportPayload.ResumeSuggestionItem(
                                "workExperience", "Redis 사용", "Redis 캐싱 도입 목적과 TTL 전략을 문서화", "구체화")),
                List.of());
        when(aiExtractor.generateAdvisorReport(any(), any())).thenReturn(payload);
        when(matchRepository.findVisibleByUserId(1L)).thenReturn(List.of());
        when(jobRepository.findByIds(any())).thenReturn(List.of());
        when(githubAnalysisRepository.findAllByUserId(1L)).thenReturn(List.of());

        AdvisorReport report = AdvisorReport.generating(1L, "MANUAL");
        generator().tryGenerate(report, CandidateGraph.empty(1L), 1L, null);

        assertThat(report.getResumeSuggestions()).hasSize(1);
        assertThat(report.getResumeSuggestions().get(0).improved()).doesNotContain("70%");
    }

    @Test
    void tryGenerate_llmEchoesGapTypeAsSkillName_sanitizedToDisplayName() {
        AdvisorReportPayload payload = new AdvisorReportPayload(
                "헤드라인", "요약", List.of(),
                List.of(new AdvisorReportPayload.SkillGapItem(
                        "ROLE_FIT_GAP", 1, "포트폴리오가 목표 역할과 안 맞음", "ROLE_FIT_GAP")),
                List.of(), List.of(), List.of());
        when(aiExtractor.generateAdvisorReport(any(), any())).thenReturn(payload);
        when(matchRepository.findVisibleByUserId(1L)).thenReturn(List.of());
        when(jobRepository.findByIds(any())).thenReturn(List.of());
        when(githubAnalysisRepository.findAllByUserId(1L)).thenReturn(List.of());

        AdvisorReport report = AdvisorReport.generating(1L, "MANUAL");
        generator().tryGenerate(report, CandidateGraph.empty(1L), 1L, null);

        assertThat(report.getMissingSkills().get(0).getSkillName()).isEqualTo("Role Fit");
        assertThat(report.getMissingSkills().get(0).getGapTypeOrDefault()).isEqualTo(GapType.ROLE_FIT_GAP);
    }

    @Test
    void tryGenerate_realSkillNameDifferentFromGapType_keptAsIs() {
        AdvisorReportPayload payload = new AdvisorReportPayload(
                "헤드라인", "요약", List.of(),
                List.of(new AdvisorReportPayload.SkillGapItem("Kubernetes", 1, "미보유", "SKILL_GAP")),
                List.of(), List.of(), List.of());
        when(aiExtractor.generateAdvisorReport(any(), any())).thenReturn(payload);
        when(matchRepository.findVisibleByUserId(1L)).thenReturn(List.of());
        when(jobRepository.findByIds(any())).thenReturn(List.of());
        when(githubAnalysisRepository.findAllByUserId(1L)).thenReturn(List.of());

        AdvisorReport report = AdvisorReport.generating(1L, "MANUAL");
        generator().tryGenerate(report, CandidateGraph.empty(1L), 1L, null);

        assertThat(report.getMissingSkills().get(0).getSkillName()).isEqualTo("Kubernetes");
    }

    @Test
    void tryGenerate_nullGenerationFields_defaultsToEmptyLists() {
        AdvisorReportPayload payload = new AdvisorReportPayload(
                "헤드라인", "요약", List.of(), List.of(), List.of(), null, null);
        when(aiExtractor.generateAdvisorReport(any(), any())).thenReturn(payload);
        when(matchRepository.findVisibleByUserId(1L)).thenReturn(List.of());
        when(jobRepository.findByIds(any())).thenReturn(List.of());
        when(githubAnalysisRepository.findAllByUserId(1L)).thenReturn(List.of());

        AdvisorReport report = AdvisorReport.generating(1L, "MANUAL");
        generator().tryGenerate(report, CandidateGraph.empty(1L), 1L, null);

        assertThat(report.getResumeSuggestions()).isEmpty();
        assertThat(report.getLearningRoadmap()).isEmpty();
    }
}

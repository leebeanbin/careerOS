package com.careeros.domain.digest.step;

import com.careeros.domain.candidate.entity.CandidateGraph;
import com.careeros.domain.candidate.entity.CandidateSkill;
import com.careeros.domain.candidate.entity.EvidenceStrength;
import com.careeros.domain.candidate.repository.CandidateGraphRepository;
import com.careeros.domain.job.entity.*;
import com.careeros.global.ai.harness.AgentContext;
import com.careeros.global.ai.harness.AgentIntent;
import com.careeros.global.ai.harness.tool.GenerateNarrativeTool;
import com.careeros.global.outbound.dto.DinoJobDigestPayload;
import com.careeros.global.outbound.dto.JobCardDto;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AiEnrichDigestStepTest {

    @Mock CandidateGraphRepository candidateGraphRepository;
    @Mock GenerateNarrativeTool generateNarrativeTool;
    @InjectMocks AiEnrichDigestStep step;

    @Test
    void execute_graphExists_cardReceivesNarrative() {
        CandidateGraph graph = graphWithSkills(1L, "Java", "Spring");
        when(candidateGraphRepository.findByUserId(1L)).thenReturn(Optional.of(graph));
        when(generateNarrativeTool.invoke(any())).thenReturn("Great match for backend role.");

        AgentContext result = step.execute(ctxWith(1L, "job-1", "job description"));

        DinoJobDigestPayload payload = result.get("digestPayload");
        assertThat(payload.sections()).hasSize(1);
        assertThat(payload.sections().get(0).topJobs().get(0).narrative())
                .isEqualTo("Great match for backend role.");
    }

    @Test
    void execute_narrativeToolThrows_returnsOriginalCardWithoutPropagating() {
        CandidateGraph graph = graphWithSkills(1L, "Java");
        when(candidateGraphRepository.findByUserId(1L)).thenReturn(Optional.of(graph));
        when(generateNarrativeTool.invoke(any())).thenThrow(new RuntimeException("AI down"));

        AgentContext result = step.execute(ctxWith(1L, "job-1", "job description"));

        DinoJobDigestPayload payload = result.get("digestPayload");
        assertThat(payload.sections().get(0).topJobs().get(0).narrative()).isNull();
    }

    @Test
    void execute_graphNotFound_usesFallbackSummaryAndStillEnriches() {
        when(candidateGraphRepository.findByUserId(1L)).thenReturn(Optional.empty());
        when(generateNarrativeTool.invoke(any())).thenReturn("Matches your profile.");

        AgentContext result = step.execute(ctxWith(1L, "job-1", "job description"));

        DinoJobDigestPayload payload = result.get("digestPayload");
        assertThat(payload.sections().get(0).topJobs().get(0).narrative())
                .isEqualTo("Matches your profile.");
    }

    @Test
    void execute_emptyPayload_returnsContextUnchanged() {
        DinoJobDigestPayload empty = new DinoJobDigestPayload("2026-06-24", List.of());
        AgentContext ctx = AgentContext.of(AgentIntent.DAILY_DIGEST, null)
                .with("dedupedScores", Map.of(1L, List.of()))
                .with("digestPayload", empty);

        AgentContext result = step.execute(ctx);

        DinoJobDigestPayload payload = result.get("digestPayload");
        assertThat(payload.sections()).isEmpty();
    }

    @Test
    void execute_nullPayload_returnsContextUnchanged() {
        AgentContext ctx = AgentContext.of(AgentIntent.DAILY_DIGEST, null)
                .with("dedupedScores", Map.of());

        AgentContext result = step.execute(ctx);

        assertThat((Object) result.get("digestPayload")).isNull();
    }

    private AgentContext ctxWith(Long userId, String jobId, String description) {
        Job job = Job.create(jobId, JobSource.GREENHOUSE, jobId, "http://src", "http://apply",
                "Engineer", "Company", description, RoleCategory.BACKEND_ENGINEER,
                "KR", RemoteType.REMOTE, EmploymentType.FULL_TIME, ExperienceLevel.MID,
                List.of(), List.of());
        setId(job, jobId);

        ScoreJobsForAllUsersStep.ScoredJob scored = new ScoreJobsForAllUsersStep.ScoredJob(job, 85.0);
        JobCardDto card = new JobCardDto(jobId, "Engineer", "Company", "http://apply",
                85.0, List.of(), List.of(), null);
        DinoJobDigestPayload payload = new DinoJobDigestPayload("2026-06-24",
                List.of(new DinoJobDigestPayload.UserDigestSection(userId, List.of(card))));

        return AgentContext.of(AgentIntent.DAILY_DIGEST, null)
                .with("dedupedScores", Map.of(userId, List.of(scored)))
                .with("digestPayload", payload);
    }

    private CandidateGraph graphWithSkills(Long userId, String... skillNames) {
        CandidateGraph graph = CandidateGraph.empty(userId);
        List<CandidateSkill> skills = java.util.Arrays.stream(skillNames)
                .map(name -> CandidateSkill.of(name, 0.9, EvidenceStrength.STRONG, null))
                .toList();
        graph.applyAnalysis(skills, List.of(), List.of(), "Backend");
        return graph;
    }

    private void setId(Job job, String id) {
        try {
            var field = Job.class.getDeclaredField("id");
            field.setAccessible(true);
            field.set(job, id);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}

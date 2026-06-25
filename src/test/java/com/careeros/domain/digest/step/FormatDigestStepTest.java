package com.careeros.domain.digest.step;

import com.careeros.domain.candidate.entity.CandidateGraph;
import com.careeros.domain.candidate.repository.CandidateGraphRepository;
import com.careeros.domain.job.entity.*;
import com.careeros.global.ai.harness.AgentContext;
import com.careeros.global.ai.harness.AgentIntent;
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
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FormatDigestStepTest {

    @Mock CandidateGraphRepository candidateGraphRepository;
    @InjectMocks FormatDigestStep step;

    @Test
    void execute_emptyDedupedScores_returnsEmptyPayload() {
        AgentContext ctx = AgentContext.of(AgentIntent.DAILY_DIGEST, null)
                .with("dedupedScores", Map.of());

        AgentContext result = step.execute(ctx);

        DinoJobDigestPayload payload = result.get("digestPayload");
        assertThat(payload.sections()).isEmpty();
    }

    @Test
    void execute_noGraph_treatsAllSkillsAsMissing() {
        Job job = jobWithSkills("j1", List.of("Java", "Kotlin"));
        Map<Long, List<ScoreJobsForAllUsersStep.ScoredJob>> dedupedScores =
                Map.of(1L, List.of(new ScoreJobsForAllUsersStep.ScoredJob(job, 80.0)));
        AgentContext ctx = AgentContext.of(AgentIntent.DAILY_DIGEST, null)
                .with("dedupedScores", dedupedScores);
        when(candidateGraphRepository.findByUserId(1L)).thenReturn(Optional.empty());

        AgentContext result = step.execute(ctx);

        DinoJobDigestPayload payload = result.get("digestPayload");
        JobCardDto card = payload.sections().get(0).topJobs().get(0);
        assertThat(card.matchedSkills()).isEmpty();
        assertThat(card.missingSkills()).containsExactlyInAnyOrder("Java", "Kotlin");
    }

    @Test
    void execute_withGraph_classifiesMatchedAndMissing() {
        Job job = jobWithSkills("j1", List.of("Java", "Python"));
        Map<Long, List<ScoreJobsForAllUsersStep.ScoredJob>> dedupedScores =
                Map.of(1L, List.of(new ScoreJobsForAllUsersStep.ScoredJob(job, 80.0)));
        AgentContext ctx = AgentContext.of(AgentIntent.DAILY_DIGEST, null)
                .with("dedupedScores", dedupedScores);

        CandidateGraph graph = CandidateGraph.empty(1L);
        when(candidateGraphRepository.findByUserId(1L)).thenReturn(Optional.of(graph));

        AgentContext result = step.execute(ctx);

        DinoJobDigestPayload payload = result.get("digestPayload");
        JobCardDto card = payload.sections().get(0).topJobs().get(0);
        // empty graph has no skills → everything is missing
        assertThat(card.matchedSkills()).isEmpty();
        assertThat(card.missingSkills()).hasSize(2);
    }

    private Job jobWithSkills(String id, List<String> skillNames) {
        List<JobSkill> skills = skillNames.stream()
                .map(JobSkill::required)
                .toList();
        return Job.create(id, JobSource.GREENHOUSE, id,
                "http://src", null, "Engineer", "Acme", "desc",
                RoleCategory.BACKEND_ENGINEER, "KR",
                RemoteType.REMOTE, EmploymentType.FULL_TIME, ExperienceLevel.MID,
                skills, List.of());
    }
}

package com.careeros.domain.digest.step;

import com.careeros.domain.candidate.entity.CandidateGraph;
import com.careeros.domain.candidate.repository.CandidateGraphRepository;
import com.careeros.domain.candidate.repository.CandidatePreferenceRepository;
import com.careeros.domain.job.entity.*;
import com.careeros.domain.match.entity.ScoreBreakdown;
import com.careeros.global.ai.harness.AgentContext;
import com.careeros.global.ai.harness.AgentIntent;
import com.careeros.global.ai.harness.tool.MatchCalculatorTool;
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
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ScoreJobsForAllUsersStepTest {

    @Mock CandidateGraphRepository candidateGraphRepository;
    @Mock CandidatePreferenceRepository candidatePreferenceRepository;
    @Mock MatchCalculatorTool matchCalculatorTool;
    @InjectMocks ScoreJobsForAllUsersStep step;

    @Test
    void execute_emptyJobs_returnsEmptyMap() {
        AgentContext ctx = AgentContext.of(AgentIntent.DAILY_DIGEST, 1L).with("newJobs", List.of());

        AgentContext result = step.execute(ctx);

        Map<?, ?> scores = result.get("scoresByUser");
        assertThat(scores).isEmpty();
        verifyNoInteractions(candidateGraphRepository);
    }

    @Test
    void execute_noUsers_returnsEmptyMap() {
        AgentContext ctx = AgentContext.of(AgentIntent.DAILY_DIGEST, null)
                .with("newJobs", List.of(job("j1")));
        when(candidateGraphRepository.findAllReadyUserIds()).thenReturn(List.of());

        AgentContext result = step.execute(ctx);

        Map<?, ?> scores = result.get("scoresByUser");
        assertThat(scores).isEmpty();
    }

    @Test
    void execute_topNLimit_keepsOnlyTop5() {
        CandidateGraph graph = CandidateGraph.empty(1L);
        when(candidateGraphRepository.findAllReadyUserIds()).thenReturn(List.of(1L));
        when(candidateGraphRepository.findByUserId(1L)).thenReturn(Optional.of(graph));
        when(candidatePreferenceRepository.findByUserId(1L)).thenReturn(Optional.empty());

        List<Job> jobs = List.of(job("j1"), job("j2"), job("j3"), job("j4"), job("j5"), job("j6"));
        AgentContext ctx = AgentContext.of(AgentIntent.DAILY_DIGEST, null).with("newJobs", jobs);

        when(matchCalculatorTool.invoke(any())).thenAnswer(inv -> {
            MatchCalculatorTool.Input input = inv.getArgument(0);
            int idx = jobs.indexOf(input.job());
            return ScoreBreakdown.of(idx * 10, 0, 0, 0, 0);
        });

        AgentContext result = step.execute(ctx);

        Map<Long, List<ScoreJobsForAllUsersStep.ScoredJob>> scores = result.get("scoresByUser");
        assertThat(scores.get(1L)).hasSize(5);
    }

    @Test
    void execute_sortsByScoreDescending() {
        CandidateGraph graph = CandidateGraph.empty(1L);
        when(candidateGraphRepository.findAllReadyUserIds()).thenReturn(List.of(1L));
        when(candidateGraphRepository.findByUserId(1L)).thenReturn(Optional.of(graph));
        when(candidatePreferenceRepository.findByUserId(1L)).thenReturn(Optional.empty());

        Job lowJob = job("low");
        Job highJob = job("high");
        AgentContext ctx = AgentContext.of(AgentIntent.DAILY_DIGEST, null)
                .with("newJobs", List.of(lowJob, highJob));

        when(matchCalculatorTool.invoke(any())).thenAnswer(inv -> {
            MatchCalculatorTool.Input input = inv.getArgument(0);
            return input.job() == highJob
                    ? ScoreBreakdown.of(100, 100, 100, 100, 100)
                    : ScoreBreakdown.of(10, 0, 0, 0, 0);
        });

        AgentContext result = step.execute(ctx);

        List<ScoreJobsForAllUsersStep.ScoredJob> scored = ((Map<Long, List<ScoreJobsForAllUsersStep.ScoredJob>>) result.get("scoresByUser")).get(1L);
        assertThat(scored.get(0).job()).isSameAs(highJob);
    }

    private Job job(String id) {
        Job j = Job.create(id, JobSource.GREENHOUSE, id,
                "http://src", null, "Engineer", "Acme", "desc",
                RoleCategory.BACKEND_ENGINEER, "KR",
                RemoteType.REMOTE, EmploymentType.FULL_TIME, ExperienceLevel.MID,
                List.of(), List.of());
        return j;
    }
}

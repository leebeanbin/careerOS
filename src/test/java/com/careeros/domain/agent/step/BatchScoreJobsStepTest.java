package com.careeros.domain.agent.step;

import com.careeros.domain.candidate.entity.CandidateGraph;
import com.careeros.domain.digest.step.ScoreJobsForAllUsersStep;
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
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BatchScoreJobsStepTest {

    @Mock MatchCalculatorTool matchCalculatorTool;
    @InjectMocks BatchScoreJobsStep step;

    @Test
    void execute_ranksByScoreDescending_returnsTop10() {
        List<Job> jobs = IntStream.rangeClosed(1, 15)
                .mapToObj(i -> makeJob("job-" + i))
                .collect(Collectors.toList());

        when(matchCalculatorTool.invoke(any())).thenAnswer(inv -> {
            MatchCalculatorTool.Input input = inv.getArgument(0);
            String jobId = input.job().getRawJobId();
            int index = Integer.parseInt(jobId.replace("job-", ""));
            return ScoreBreakdown.of(index, 0, 0, 0, 0);
        });

        CandidateGraph graph = CandidateGraph.empty(1L);
        AgentContext ctx = AgentContext.of(AgentIntent.RESUME_MATCHING, 1L)
                .with("candidateJobs", jobs)
                .with("candidateGraph", graph);

        AgentContext result = step.execute(ctx);

        List<ScoreJobsForAllUsersStep.ScoredJob> scored = result.get("scoredJobs");
        assertThat(scored).hasSize(10);
        assertThat(scored.get(0).job().getRawJobId()).isEqualTo("job-15");
        assertThat(scored.get(9).job().getRawJobId()).isEqualTo("job-6");
    }

    @Test
    void execute_storesScoredJobsInContext() {
        List<Job> jobs = List.of(makeJob("job-1"));
        when(matchCalculatorTool.invoke(any())).thenReturn(ScoreBreakdown.of(80, 0, 0, 0, 0));

        CandidateGraph graph = CandidateGraph.empty(1L);
        AgentContext ctx = AgentContext.of(AgentIntent.RESUME_MATCHING, 1L)
                .with("candidateJobs", jobs)
                .with("candidateGraph", graph);

        AgentContext result = step.execute(ctx);

        assertThat(result.has("scoredJobs")).isTrue();
        List<ScoreJobsForAllUsersStep.ScoredJob> scored = result.get("scoredJobs");
        assertThat(scored).hasSize(1);
    }

    @Test
    void execute_noPreference_doesNotFail() {
        List<Job> jobs = List.of(makeJob("job-1"), makeJob("job-2"));
        when(matchCalculatorTool.invoke(any())).thenReturn(ScoreBreakdown.of(70, 0, 0, 0, 0));

        CandidateGraph graph = CandidateGraph.empty(1L);
        AgentContext ctx = AgentContext.of(AgentIntent.RESUME_MATCHING, 1L)
                .with("candidateJobs", jobs)
                .with("candidateGraph", graph);

        AgentContext result = step.execute(ctx);

        assertThat((List<?>) result.get("scoredJobs")).hasSize(2);
    }

    private Job makeJob(String rawJobId) {
        return Job.create(rawJobId, JobSource.GREENHOUSE, rawJobId,
                "http://source/" + rawJobId, "http://apply/" + rawJobId,
                "Engineer", "Company", "desc",
                RoleCategory.BACKEND_ENGINEER, "KR",
                RemoteType.REMOTE, EmploymentType.FULL_TIME,
                ExperienceLevel.MID, List.of(), List.of());
    }
}

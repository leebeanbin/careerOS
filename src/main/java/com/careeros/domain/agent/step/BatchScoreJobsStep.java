package com.careeros.domain.agent.step;

import com.careeros.domain.candidate.entity.CandidateGraph;
import com.careeros.domain.candidate.entity.CandidatePreference;
import com.careeros.domain.job.entity.Job;
import com.careeros.domain.match.entity.ScoreBreakdown;
import com.careeros.global.ai.harness.AgentContext;
import com.careeros.global.ai.harness.AgentStep;
import com.careeros.global.ai.harness.tool.MatchCalculatorTool;
import com.careeros.domain.digest.step.ScoreJobsForAllUsersStep;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
@Slf4j
public class BatchScoreJobsStep implements AgentStep {

    private static final int TOP_N = 10;

    private final MatchCalculatorTool matchCalculatorTool;

    @Override
    public String name() {
        return "agent.batchScoreJobs";
    }

    @Override
    public AgentContext execute(AgentContext ctx) {
        List<Job> jobs = ctx.get("candidateJobs");
        CandidateGraph graph = ctx.get("candidateGraph");
        CandidatePreference preference = ctx.has("candidatePreference") ? ctx.get("candidatePreference") : null;

        List<ScoreJobsForAllUsersStep.ScoredJob> scoredJobs = jobs.stream()
                .map(job -> {
                    ScoreBreakdown sb = matchCalculatorTool.invoke(
                            new MatchCalculatorTool.Input(graph, job, preference));
                    return new ScoreJobsForAllUsersStep.ScoredJob(job, sb.getTotal());
                })
                .sorted(Comparator.comparingDouble(ScoreJobsForAllUsersStep.ScoredJob::score).reversed())
                .limit(TOP_N)
                .collect(Collectors.toList());

        log.info("[agent] scored and ranked top {} jobs for userId={}", scoredJobs.size(), ctx.userId());
        return ctx.with("scoredJobs", scoredJobs);
    }
}

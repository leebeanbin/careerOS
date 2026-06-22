package com.careeros.domain.digest.step;

import com.careeros.domain.candidate.entity.CandidateGraph;
import com.careeros.domain.candidate.entity.CandidatePreference;
import com.careeros.domain.candidate.repository.CandidateGraphRepository;
import com.careeros.domain.candidate.repository.CandidatePreferenceRepository;
import com.careeros.domain.job.entity.Job;
import com.careeros.domain.match.entity.ScoreBreakdown;
import com.careeros.global.ai.harness.AgentContext;
import com.careeros.global.ai.harness.AgentStep;
import com.careeros.global.ai.harness.tool.MatchCalculatorTool;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
@Slf4j
public class ScoreJobsForAllUsersStep implements AgentStep {

    private static final int TOP_N = 5;

    private final CandidateGraphRepository candidateGraphRepository;
    private final CandidatePreferenceRepository candidatePreferenceRepository;
    private final MatchCalculatorTool matchCalculatorTool;

    @Override
    public String name() {
        return "digest.scoreJobsForAllUsers";
    }

    @Override
    @SuppressWarnings("unchecked")
    public AgentContext execute(AgentContext ctx) {
        List<Job> jobs = ctx.get("newJobs");
        if (jobs == null || jobs.isEmpty()) {
            return ctx.with("scoresByUser", Map.of());
        }

        List<Long> userIds = candidateGraphRepository.findAllReadyUserIds();
        Map<Long, List<ScoredJob>> scoresByUser = new LinkedHashMap<>();

        for (Long userId : userIds) {
            CandidateGraph graph = candidateGraphRepository.findByUserId(userId).orElse(null);
            if (graph == null) continue;
            CandidatePreference preference = candidatePreferenceRepository.findByUserId(userId).orElse(null);

            List<ScoredJob> scored = jobs.stream()
                    .map(job -> {
                        ScoreBreakdown sb = matchCalculatorTool.invoke(
                                new MatchCalculatorTool.Input(graph, job, preference));
                        return new ScoredJob(job, sb.getTotal());
                    })
                    .sorted(Comparator.comparingDouble(ScoredJob::score).reversed())
                    .limit(TOP_N)
                    .collect(Collectors.toList());

            scoresByUser.put(userId, scored);
        }

        log.info("[digest] scored jobs for {} users", scoresByUser.size());
        return ctx.with("scoresByUser", scoresByUser);
    }

    public record ScoredJob(Job job, double score) {}
}

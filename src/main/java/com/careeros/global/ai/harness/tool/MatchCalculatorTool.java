package com.careeros.global.ai.harness.tool;

import com.careeros.domain.candidate.entity.CandidateGraph;
import com.careeros.domain.candidate.entity.CandidatePreference;
import com.careeros.domain.job.entity.Job;
import com.careeros.domain.match.entity.ScoreBreakdown;
import com.careeros.domain.match.service.MatchCalculator;
import com.careeros.global.ai.harness.AgentTool;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class MatchCalculatorTool implements AgentTool<MatchCalculatorTool.Input, ScoreBreakdown> {

    private final MatchCalculator matchCalculator;

    public record Input(CandidateGraph graph, Job job, CandidatePreference preference) {}

    @Override
    public String name() {
        return "match.calculate";
    }

    @Override
    public ScoreBreakdown invoke(Input input) {
        return matchCalculator.calculate(input.graph(), input.job(), input.preference());
    }
}

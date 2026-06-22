package com.careeros.domain.agent.step;

import com.careeros.domain.candidate.entity.CandidateGraph;
import com.careeros.domain.candidate.entity.GraphStatus;
import com.careeros.domain.candidate.repository.CandidateGraphRepository;
import com.careeros.global.ai.harness.AgentContext;
import com.careeros.global.ai.harness.AgentStep;
import com.careeros.global.exception.DomainException;
import com.careeros.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class LoadCandidateContextStep implements AgentStep {

    private final CandidateGraphRepository candidateGraphRepository;

    @Override
    public String name() {
        return "agent.loadCandidateContext";
    }

    @Override
    public AgentContext execute(AgentContext ctx) {
        CandidateGraph graph = ctx.has("candidateGraph")
                ? ctx.get("candidateGraph")
                : candidateGraphRepository.getByUserIdOrThrow(ctx.userId());

        if (graph.getStatus() != GraphStatus.READY) {
            throw new DomainException(ErrorCode.CANDIDATE_NOT_FOUND,
                    "CandidateGraph is not READY for userId=" + ctx.userId());
        }
        return ctx.with("candidateGraph", graph);
    }
}

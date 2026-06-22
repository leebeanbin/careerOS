package com.careeros.domain.onboarding.step;

import com.careeros.domain.candidate.entity.CandidateGraph;
import com.careeros.domain.candidate.entity.GraphStatus;
import com.careeros.domain.candidate.repository.CandidateGraphRepository;
import com.careeros.domain.candidate.service.CandidateGraphBuilder;
import com.careeros.domain.onboarding.entity.OnboardingSession;
import com.careeros.global.ai.harness.AgentContext;
import com.careeros.global.ai.harness.AgentStep;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class BuildInitialGraphStep implements AgentStep {

    private final CandidateGraphBuilder candidateGraphBuilder;
    private final CandidateGraphRepository candidateGraphRepository;

    @Override
    public String name() {
        return "onboarding.buildInitialGraph";
    }

    @Override
    public AgentContext execute(AgentContext ctx) {
        OnboardingSession session = ctx.get("onboardingSession");
        Long userId = ctx.userId();
        String resumeId = session.getResumeId();

        if (resumeId != null && !resumeId.isBlank()) {
            candidateGraphBuilder.rebuild(userId, resumeId);
        }

        CandidateGraph graph = candidateGraphRepository.findByUserId(userId).orElse(null);
        String status = graph != null ? graph.getStatus().name() : GraphStatus.EMPTY.name();

        log.info("[onboarding] graph built for userId={} status={}", userId, status);
        return ctx.with("graphStatus", status);
    }
}

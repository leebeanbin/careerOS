package com.careeros.domain.onboarding.step;

import com.careeros.domain.candidate.entity.CandidateGraph;
import com.careeros.domain.candidate.entity.GraphStatus;
import com.careeros.domain.candidate.repository.CandidateGraphRepository;
import com.careeros.domain.candidate.service.CandidateGraphBuilder;
import com.careeros.domain.onboarding.entity.OnboardingSession;
import com.careeros.global.ai.harness.AgentContext;
import com.careeros.global.ai.harness.AgentIntent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BuildInitialGraphStepTest {

    @Mock CandidateGraphBuilder candidateGraphBuilder;
    @Mock CandidateGraphRepository candidateGraphRepository;
    @InjectMocks BuildInitialGraphStep step;

    @Test
    void execute_withResumeId_rebuildsGraph() {
        OnboardingSession session = OnboardingSession.create(1L, null, null);
        session.setResumeId("r-1");
        AgentContext ctx = AgentContext.of(AgentIntent.ONBOARDING, 1L)
                .with("onboardingSession", session);
        when(candidateGraphRepository.findByUserId(1L)).thenReturn(Optional.of(CandidateGraph.empty(1L)));

        AgentContext result = step.execute(ctx);

        verify(candidateGraphBuilder).rebuild(1L, "r-1");
        assertThat((String) result.get("graphStatus")).isEqualTo(GraphStatus.EMPTY.name());
    }

    @Test
    void execute_noResumeId_skipsRebuild() {
        OnboardingSession session = OnboardingSession.create(1L, null, null);
        AgentContext ctx = AgentContext.of(AgentIntent.ONBOARDING, 1L)
                .with("onboardingSession", session);
        when(candidateGraphRepository.findByUserId(1L)).thenReturn(Optional.empty());

        AgentContext result = step.execute(ctx);

        verifyNoInteractions(candidateGraphBuilder);
        assertThat((String) result.get("graphStatus")).isEqualTo(GraphStatus.EMPTY.name());
    }
}

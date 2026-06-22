package com.careeros.domain.onboarding.step;

import com.careeros.domain.onboarding.entity.ChannelType;
import com.careeros.domain.onboarding.entity.OnboardingSession;
import com.careeros.domain.onboarding.entity.OnboardingState;
import com.careeros.domain.resume.service.ResumeAnalysisService;
import com.careeros.global.ai.harness.AgentContext;
import com.careeros.global.ai.harness.AgentIntent;
import com.careeros.global.ai.harness.context.ContextPruner;
import com.careeros.global.ai.harness.token.SmartTruncationStrategy;
import com.careeros.global.ai.harness.token.TextTruncationStrategy;
import com.careeros.global.ai.harness.token.TokenBudgetManager;
import com.careeros.global.ai.harness.HarnessProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProcessResumeUploadStepTest {

    @Mock ResumeAnalysisService resumeAnalysisService;
    @Mock HarnessProperties harnessProperties;

    private ProcessResumeUploadStep step;
    private OnboardingSession session;

    @BeforeEach
    void setUp() {
        TextTruncationStrategy truncationStrategy = new SmartTruncationStrategy();
        TokenBudgetManager tokenBudgetManager = new TokenBudgetManager(harnessProperties, truncationStrategy);
        ContextPruner contextPruner = new ContextPruner();
        step = new ProcessResumeUploadStep(resumeAnalysisService, tokenBudgetManager, contextPruner);

        session = OnboardingSession.create(1L, ChannelType.DISCORD, "discord-user-1");
        session.setResumeId("resume-abc");
        session.advanceTo(OnboardingState.RESUME);
    }

    @Test
    void execute_resumePresent_triggersAnalysis() {
        AgentContext ctx = AgentContext.of(AgentIntent.ONBOARDING, 1L)
                .with("onboardingSession", session);

        step.execute(ctx);

        verify(resumeAnalysisService).analyze(1L, "resume-abc");
    }

    @Test
    void execute_rawResumeTextPresent_truncatesAndPrunes() {
        when(harnessProperties.budgetFor("resume-extraction")).thenReturn(100);
        String longText = "A".repeat(500);
        AgentContext ctx = AgentContext.of(AgentIntent.ONBOARDING, 1L)
                .with("onboardingSession", session)
                .with("rawResumeText", longText);

        AgentContext result = step.execute(ctx);

        assertThat(result.has("rawResumeText")).isFalse();
        assertThat(result.has("resumeText")).isTrue();
        String truncated = result.get("resumeText");
        assertThat(truncated.length()).isLessThanOrEqualTo(100);
    }

    @Test
    void execute_noResumeId_skips() {
        session.setResumeId(null);
        AgentContext ctx = AgentContext.of(AgentIntent.ONBOARDING, 1L)
                .with("onboardingSession", session);

        AgentContext result = step.execute(ctx);

        verify(resumeAnalysisService, never()).analyze(any(), any());
        assertThat(result.has("resumeSkipped")).isTrue();
    }
}

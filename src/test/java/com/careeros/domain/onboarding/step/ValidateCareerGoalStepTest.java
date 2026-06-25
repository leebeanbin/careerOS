package com.careeros.domain.onboarding.step;

import com.careeros.domain.onboarding.entity.OnboardingSession;
import com.careeros.global.ai.harness.AgentContext;
import com.careeros.global.ai.harness.AgentIntent;
import com.careeros.global.exception.DomainException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ValidateCareerGoalStepTest {

    ValidateCareerGoalStep step = new ValidateCareerGoalStep();

    @Test
    void execute_validGoal_putsGoalInContext() {
        OnboardingSession session = OnboardingSession.create(1L, null, null);
        session.setCareerGoalText("백엔드 개발자가 되고 싶습니다");
        AgentContext ctx = AgentContext.of(AgentIntent.ONBOARDING, 1L)
                .with("onboardingSession", session);

        AgentContext result = step.execute(ctx);

        assertThat((String) result.get("careerGoal")).isEqualTo("백엔드 개발자가 되고 싶습니다");
    }

    @Test
    void execute_nullGoal_throwsDomainException() {
        OnboardingSession session = OnboardingSession.create(1L, null, null);
        AgentContext ctx = AgentContext.of(AgentIntent.ONBOARDING, 1L)
                .with("onboardingSession", session);

        assertThatThrownBy(() -> step.execute(ctx)).isInstanceOf(DomainException.class);
    }

    @Test
    void execute_blankGoal_throwsDomainException() {
        OnboardingSession session = OnboardingSession.create(1L, null, null);
        session.setCareerGoalText("   ");
        AgentContext ctx = AgentContext.of(AgentIntent.ONBOARDING, 1L)
                .with("onboardingSession", session);

        assertThatThrownBy(() -> step.execute(ctx)).isInstanceOf(DomainException.class);
    }
}

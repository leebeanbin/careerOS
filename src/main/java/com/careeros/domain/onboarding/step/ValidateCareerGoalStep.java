package com.careeros.domain.onboarding.step;

import com.careeros.domain.onboarding.entity.OnboardingSession;
import com.careeros.global.ai.harness.AgentContext;
import com.careeros.global.ai.harness.AgentStep;
import com.careeros.global.exception.DomainException;
import com.careeros.global.exception.ErrorCode;
import org.springframework.stereotype.Component;


@Component
public class ValidateCareerGoalStep implements AgentStep {

    @Override
    public String name() {
        return "onboarding.validateCareerGoal";
    }

    @Override
    public AgentContext execute(AgentContext ctx) {
        OnboardingSession session = ctx.get("onboardingSession");
        String goal = session.getCareerGoalText();
        if (goal == null || goal.isBlank()) {
            throw new DomainException(ErrorCode.INVALID_REQUEST, "커리어 목표가 입력되지 않았습니다.");
        }
        return ctx.with("careerGoal", goal);
    }
}

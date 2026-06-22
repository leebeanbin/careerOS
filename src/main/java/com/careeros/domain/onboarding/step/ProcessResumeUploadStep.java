package com.careeros.domain.onboarding.step;

import com.careeros.domain.onboarding.entity.OnboardingSession;
import com.careeros.domain.resume.service.ResumeAnalysisService;
import com.careeros.global.ai.harness.AgentContext;
import com.careeros.global.ai.harness.AgentStep;
import com.careeros.global.ai.harness.context.ContextPruner;
import com.careeros.global.ai.harness.token.TokenBudgetManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class ProcessResumeUploadStep implements AgentStep {

    private final ResumeAnalysisService resumeAnalysisService;
    private final TokenBudgetManager tokenBudgetManager;
    private final ContextPruner contextPruner;

    @Override
    public String name() {
        return "onboarding.processResumeUpload";
    }

    @Override
    public AgentContext execute(AgentContext ctx) {
        OnboardingSession session = ctx.get("onboardingSession");
        String resumeId = session.getResumeId();

        if (resumeId == null || resumeId.isBlank()) {
            log.info("[onboarding] resume skipped for userId={}", ctx.userId());
            return ctx.with("resumeSkipped", true);
        }

        if (ctx.has("rawResumeText")) {
            String rawText = ctx.get("rawResumeText");
            String truncated = tokenBudgetManager.applyBudget(rawText, "resume-extraction");
            ctx = ctx.with("resumeText", truncated);
            ctx = contextPruner.prune(ctx, "rawResumeText");
        }

        resumeAnalysisService.analyze(ctx.userId(), resumeId);
        log.info("[onboarding] resume analysis triggered for resumeId={} userId={}", resumeId, ctx.userId());
        return ctx.with("resumeId", resumeId);
    }
}

package com.careeros.global.ai.harness;

import com.careeros.domain.agent.step.BatchScoreJobsStep;
import com.careeros.domain.agent.step.DiscordNotifyStep;
import com.careeros.domain.agent.step.FindSimilarJobsStep;
import com.careeros.domain.agent.step.GenerateMatchNarrativeStep;
import com.careeros.domain.agent.step.LoadCandidateContextStep;
import com.careeros.domain.digest.step.*;
import com.careeros.domain.onboarding.step.*;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@Primary
@RequiredArgsConstructor
public class DefaultAgentPlanner implements AgentPlanner {

    private final FetchNewJobsStep fetchNewJobsStep;
    private final ScoreJobsForAllUsersStep scoreJobsForAllUsersStep;
    private final DeduplicateDigestStep deduplicateDigestStep;
    private final FormatDigestStep formatDigestStep;
    private final AiEnrichDigestStep aiEnrichDigestStep;
    private final PostToWebhookStep postToWebhookStep;

    private final LoadCandidateContextStep loadCandidateContextStep;
    private final FindSimilarJobsStep findSimilarJobsStep;
    private final BatchScoreJobsStep batchScoreJobsStep;
    private final GenerateMatchNarrativeStep generateMatchNarrativeStep;
    private final DiscordNotifyStep discordNotifyStep;

    private final ValidateCareerGoalStep validateCareerGoalStep;
    private final ProcessResumeUploadStep processResumeUploadStep;
    private final AnalyzePinnedReposStep analyzePinnedReposStep;
    private final BuildInitialGraphStep buildInitialGraphStep;

    @Override
    public AgentPlan plan(AgentIntent intent) {
        return switch (intent) {
            case DAILY_DIGEST -> new AgentPlan(intent, List.of(
                    fetchNewJobsStep,
                    scoreJobsForAllUsersStep,
                    deduplicateDigestStep,
                    formatDigestStep,
                    aiEnrichDigestStep,
                    postToWebhookStep
            ));
            case RESUME_MATCHING -> new AgentPlan(intent, List.of(
                    loadCandidateContextStep,
                    findSimilarJobsStep,
                    batchScoreJobsStep,
                    generateMatchNarrativeStep,
                    discordNotifyStep
            ));
            case ONBOARDING -> new AgentPlan(intent, List.of(
                    validateCareerGoalStep,
                    processResumeUploadStep,
                    analyzePinnedReposStep,
                    buildInitialGraphStep
            ));
        };
    }
}

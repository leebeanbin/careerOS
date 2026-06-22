package com.careeros.domain.onboarding.step;

import com.careeros.domain.github.client.GithubClient;
import com.careeros.domain.github.client.RepositorySnapshot;
import com.careeros.domain.github.service.GithubAnalysisService;
import com.careeros.domain.github.strategy.HybridRepoSelectionStrategy;
import com.careeros.domain.onboarding.entity.OnboardingSession;
import com.careeros.global.ai.harness.AgentContext;
import com.careeros.global.ai.harness.AgentStep;
import com.careeros.global.ai.harness.token.TokenBudgetManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

@Component
@RequiredArgsConstructor
@Slf4j
public class AnalyzePinnedReposStep implements AgentStep {

    private final GithubClient githubClient;
    private final HybridRepoSelectionStrategy hybridRepoSelectionStrategy;
    private final GithubAnalysisService githubAnalysisService;
    private final TokenBudgetManager tokenBudgetManager;

    @Override
    public String name() {
        return "onboarding.analyzePinnedRepos";
    }

    @Override
    public AgentContext execute(AgentContext ctx) {
        OnboardingSession session = ctx.get("onboardingSession");
        String githubUsername = session.getGithubUsername();

        if (githubUsername == null || githubUsername.isBlank()) {
            log.info("[onboarding] github skipped for userId={}", ctx.userId());
            return ctx.with("githubSkipped", true);
        }

        List<RepositorySnapshot> allRepos = githubClient.fetchRepositories(githubUsername, null);
        List<String> designatedRepos = session.getDesignatedRepos() != null
                ? session.getDesignatedRepos() : List.of();

        List<RepositorySnapshot> selected = hybridRepoSelectionStrategy
                .select(allRepos, githubUsername, designatedRepos);

        log.info("[onboarding] selected {} repos for analysis userId={}", selected.size(), ctx.userId());

        String syncId = UUID.randomUUID().toString();
        githubAnalysisService.runSync(ctx.userId(), syncId, true);

        return ctx.with("selectedRepos", selected.stream()
                .map(RepositorySnapshot::name)
                .toList())
                .with("githubSyncId", syncId);
    }
}

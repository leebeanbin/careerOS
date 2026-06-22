package com.careeros.domain.github.strategy;

import com.careeros.domain.github.client.GithubClient;
import com.careeros.domain.github.client.RepositorySnapshot;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Component
@Slf4j
public class PinnedRepoStrategy implements RepoSelectionStrategy {

    private final GithubClient githubClient;
    private final int pinnedMax;

    public PinnedRepoStrategy(
            GithubClient githubClient,
            @Value("${app.github.pinned-max:6}") int pinnedMax) {
        this.githubClient = githubClient;
        this.pinnedMax = pinnedMax;
    }

    @Override
    public List<RepositorySnapshot> select(List<RepositorySnapshot> allRepos, String githubUsername) {
        List<String> pinnedNames = githubClient.fetchPinnedRepositoryNames(githubUsername, null);
        if (pinnedNames.isEmpty()) return List.of();

        Set<String> pinnedSet = pinnedNames.stream()
                .map(String::toLowerCase)
                .collect(Collectors.toSet());

        List<RepositorySnapshot> pinned = allRepos.stream()
                .filter(r -> pinnedSet.contains(r.name().toLowerCase()))
                .limit(pinnedMax)
                .collect(Collectors.toList());

        log.debug("[github] pinned repos found: {} for user={}", pinned.size(), githubUsername);
        return pinned;
    }
}

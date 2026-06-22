package com.careeros.domain.github.strategy;

import com.careeros.domain.github.client.RepositorySnapshot;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
@Slf4j
public class HybridRepoSelectionStrategy implements RepoSelectionStrategy {

    private static final int MAX_TOTAL = 15;

    private final PinnedRepoStrategy pinnedRepoStrategy;
    private final HeuristicRepoStrategy heuristicRepoStrategy;

    @Override
    public List<RepositorySnapshot> select(List<RepositorySnapshot> allRepos, String githubUsername) {
        return select(allRepos, githubUsername, List.of());
    }

    public List<RepositorySnapshot> select(List<RepositorySnapshot> allRepos,
                                           String githubUsername,
                                           List<String> designatedRepoNames) {
        Set<String> seen = new LinkedHashSet<>();
        List<RepositorySnapshot> result = new ArrayList<>();

        UserDesignatedStrategy designatedStrategy = new UserDesignatedStrategy(designatedRepoNames);
        List<RepositorySnapshot> designated = designatedStrategy.select(allRepos, githubUsername);
        addUnique(result, designated, seen);

        if (result.size() < MAX_TOTAL) {
            List<RepositorySnapshot> pinned = pinnedRepoStrategy.select(allRepos, githubUsername);
            addUnique(result, pinned, seen);
        }

        if (result.size() < MAX_TOTAL) {
            List<RepositorySnapshot> heuristic = heuristicRepoStrategy.select(allRepos, githubUsername);
            addUnique(result, heuristic, seen);
        }

        List<RepositorySnapshot> final_ = result.stream().limit(MAX_TOTAL).collect(Collectors.toList());
        log.info("[github] hybrid selection: {} repos for user={} (designated={}, total_available={})",
                final_.size(), githubUsername, designatedRepoNames.size(), allRepos.size());
        return final_;
    }

    private void addUnique(List<RepositorySnapshot> result, List<RepositorySnapshot> candidates,
                           Set<String> seen) {
        for (RepositorySnapshot r : candidates) {
            if (seen.add(r.name().toLowerCase()) && result.size() < MAX_TOTAL) {
                result.add(r);
            }
        }
    }
}

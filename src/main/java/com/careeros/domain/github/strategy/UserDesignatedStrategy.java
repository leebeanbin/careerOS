package com.careeros.domain.github.strategy;

import com.careeros.domain.github.client.RepositorySnapshot;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

public class UserDesignatedStrategy implements RepoSelectionStrategy {

    private final List<String> designatedRepos;

    public UserDesignatedStrategy(List<String> designatedRepos) {
        this.designatedRepos = designatedRepos;
    }

    @Override
    public List<RepositorySnapshot> select(List<RepositorySnapshot> allRepos, String githubUsername) {
        if (designatedRepos == null || designatedRepos.isEmpty()) return List.of();
        Set<String> names = designatedRepos.stream()
                .map(String::toLowerCase)
                .collect(Collectors.toSet());
        return allRepos.stream()
                .filter(r -> names.contains(r.name().toLowerCase()))
                .collect(Collectors.toList());
    }
}

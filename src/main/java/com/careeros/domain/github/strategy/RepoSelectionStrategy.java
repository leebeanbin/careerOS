package com.careeros.domain.github.strategy;

import com.careeros.domain.github.client.RepositorySnapshot;

import java.util.List;

public interface RepoSelectionStrategy {
    List<RepositorySnapshot> select(List<RepositorySnapshot> allRepos, String githubUsername);
}

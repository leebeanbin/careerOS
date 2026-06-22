package com.careeros.domain.github.client;

import java.util.List;

public record RepositorySnapshot(
        String repositoryId,
        String name,
        String fullName,
        String owner,
        String defaultBranch,
        String language,
        boolean fork,
        int size,
        List<GithubRepositoryFile> files
) {}

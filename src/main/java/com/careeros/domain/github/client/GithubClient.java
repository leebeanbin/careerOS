package com.careeros.domain.github.client;

import java.util.List;

public interface GithubClient {

    record GithubUserProfile(String id, String login, String name) {}

    String exchangeCodeForToken(String code);

    GithubUserProfile fetchUserProfile(String token);

    List<RepositorySnapshot> fetchRepositories(String username, String token);

    List<GithubRepositoryFile> fetchRepositoryFiles(String token, String owner, String repo);

    /** Fetches only the given paths — callers with tree knowledge avoid 404 round-trips. */
    List<GithubRepositoryFile> fetchRepositoryFiles(String token, String owner, String repo, List<String> paths);

    /** Returns all blob paths in the repository tree (single API call). Empty list on failure. */
    List<String> fetchRepositoryTree(String token, String owner, String repo, String branch);

    List<String> fetchPinnedRepositoryNames(String username, String token);
}

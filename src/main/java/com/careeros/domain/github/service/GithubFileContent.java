package com.careeros.domain.github.service;

import com.careeros.domain.github.client.GithubRepositoryFile;

import java.util.List;

/** Shared "=== path ===" block format for LLM prompt input — keep the two AI consumers in sync. */
final class GithubFileContent {

    private GithubFileContent() {}

    static String combine(List<GithubRepositoryFile> files) {
        StringBuilder sb = new StringBuilder();
        for (GithubRepositoryFile file : files) {
            if (file.content() == null || file.content().isBlank()) continue;
            sb.append("=== ").append(file.path()).append(" ===\n");
            sb.append(file.content()).append("\n\n");
        }
        return sb.toString().strip();
    }
}

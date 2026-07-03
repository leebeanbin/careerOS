package com.careeros.domain.github.service;

import com.careeros.domain.github.client.GithubRepositoryFile;

import java.util.List;

/** Shared "=== path ===" block format for LLM prompt input — keep the two AI consumers in sync. */
final class GithubFileContent {

    // per-file cap: a 50KB README would otherwise dominate the prompt budget;
    // configs/readmes front-load their signal, so head-truncation loses little
    private static final int MAX_CHARS_PER_FILE = 8_000;

    private GithubFileContent() {}

    static String combine(List<GithubRepositoryFile> files) {
        StringBuilder sb = new StringBuilder();
        for (GithubRepositoryFile file : files) {
            if (file.content() == null || file.content().isBlank()) continue;
            sb.append("=== ").append(file.path()).append(" ===\n");
            String content = file.content();
            if (content.length() > MAX_CHARS_PER_FILE) {
                sb.append(content, 0, MAX_CHARS_PER_FILE).append("\n... (truncated)");
            } else {
                sb.append(content);
            }
            sb.append("\n\n");
        }
        return sb.toString().strip();
    }
}

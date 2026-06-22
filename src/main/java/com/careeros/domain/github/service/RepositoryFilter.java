package com.careeros.domain.github.service;

import com.careeros.domain.github.client.RepositorySnapshot;
import org.springframework.stereotype.Component;

import java.util.Set;

@Component
public class RepositoryFilter {

    private static final int MIN_SIZE_KB = 5;
    private static final Set<String> EXCLUDED_LANGUAGES = Set.of("HTML", "CSS");

    public boolean shouldInclude(RepositorySnapshot repo) {
        if (repo.fork()) return false;
        if (repo.size() < MIN_SIZE_KB) return false;
        if (repo.language() != null && EXCLUDED_LANGUAGES.contains(repo.language())) return false;
        return true;
    }
}

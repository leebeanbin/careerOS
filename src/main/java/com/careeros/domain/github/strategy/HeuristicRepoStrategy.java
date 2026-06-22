package com.careeros.domain.github.strategy;

import com.careeros.domain.github.client.GithubRepositoryFile;
import com.careeros.domain.github.client.RepositorySnapshot;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

@Component
public class HeuristicRepoStrategy implements RepoSelectionStrategy {

    private static final int DEFAULT_MAX = 9;
    private static final List<String> DEPENDENCY_FILES =
            List.of("build.gradle", "pom.xml", "package.json", "requirements.txt");

    private final int maxRepos;

    public HeuristicRepoStrategy(
            @Value("${app.github.heuristic-max:9}") int maxRepos) {
        this.maxRepos = maxRepos;
    }

    @Override
    public List<RepositorySnapshot> select(List<RepositorySnapshot> allRepos, String githubUsername) {
        return allRepos.stream()
                .filter(r -> !r.fork())
                .filter(r -> r.size() > 0)
                .sorted(Comparator.comparingDouble(this::score).reversed())
                .limit(maxRepos)
                .collect(Collectors.toList());
    }

    private double score(RepositorySnapshot repo) {
        double score = 0;

        if (hasFile(repo, "README.md")) score += 3;
        if (repo.language() != null && !repo.language().isBlank()) score += 2;
        if (hasDependencyFile(repo)) score += 2;
        if (repo.size() > 1024) score += 3;
        else if (repo.size() > 100) score += 1;

        return score;
    }

    private boolean hasFile(RepositorySnapshot repo, String filename) {
        return repo.files().stream()
                .map(GithubRepositoryFile::path)
                .anyMatch(p -> p.equalsIgnoreCase(filename));
    }

    private boolean hasDependencyFile(RepositorySnapshot repo) {
        return repo.files().stream()
                .map(GithubRepositoryFile::path)
                .anyMatch(p -> DEPENDENCY_FILES.stream().anyMatch(dep -> dep.equalsIgnoreCase(p)));
    }
}

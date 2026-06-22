package com.careeros.domain.github.strategy;

import com.careeros.domain.github.client.GithubRepositoryFile;
import com.careeros.domain.github.client.RepositorySnapshot;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

class HeuristicRepoStrategyTest {

    private final HeuristicRepoStrategy strategy = new HeuristicRepoStrategy(9);

    @Test
    void select_forkRepos_excluded() {
        List<RepositorySnapshot> repos = List.of(
                repo("fork-repo", true, 1000, "Java", List.of()),
                repo("own-repo", false, 1000, "Java", List.of())
        );

        List<RepositorySnapshot> result = strategy.select(repos, "user");

        assertThat(result).hasSize(1);
        assertThat(result.get(0).name()).isEqualTo("own-repo");
    }

    @Test
    void select_emptyRepos_excluded() {
        List<RepositorySnapshot> repos = List.of(
                repo("empty", false, 0, "Java", List.of()),
                repo("real", false, 500, "Java", List.of())
        );

        List<RepositorySnapshot> result = strategy.select(repos, "user");

        assertThat(result).hasSize(1);
        assertThat(result.get(0).name()).isEqualTo("real");
    }

    @Test
    void select_repoWithReadme_rankedHigher() {
        RepositorySnapshot withReadme = repo("with-readme", false, 100, "Java",
                List.of(new GithubRepositoryFile("README.md", "", "")));
        RepositorySnapshot withoutReadme = repo("no-readme", false, 100, "Java", List.of());

        List<RepositorySnapshot> result = strategy.select(List.of(withoutReadme, withReadme), "user");

        assertThat(result.get(0).name()).isEqualTo("with-readme");
    }

    @Test
    void select_repWithDependencyFile_rankedHigher() {
        RepositorySnapshot withDep = repo("with-dep", false, 100, "Java",
                List.of(new GithubRepositoryFile("build.gradle", "", "")));
        RepositorySnapshot withoutDep = repo("no-dep", false, 100, "Java", List.of());

        List<RepositorySnapshot> result = strategy.select(List.of(withoutDep, withDep), "user");

        assertThat(result.get(0).name()).isEqualTo("with-dep");
    }

    @Test
    void select_largeRepo_rankedHigher() {
        RepositorySnapshot large = repo("large", false, 2000, "Java", List.of());
        RepositorySnapshot small = repo("small", false, 50, "Java", List.of());

        List<RepositorySnapshot> result = strategy.select(List.of(small, large), "user");

        assertThat(result.get(0).name()).isEqualTo("large");
    }

    @Test
    void select_manyRepos_limitsToMax() {
        List<RepositorySnapshot> repos = IntStream.rangeClosed(1, 15)
                .mapToObj(i -> repo("repo-" + i, false, 100 + i, "Java", List.of()))
                .collect(Collectors.toList());

        List<RepositorySnapshot> result = strategy.select(repos, "user");

        assertThat(result).hasSize(9);
    }

    @Test
    void select_noLanguage_lowerScore() {
        RepositorySnapshot withLang = repo("with-lang", false, 100, "Java", List.of());
        RepositorySnapshot noLang = repo("no-lang", false, 100, null, List.of());

        List<RepositorySnapshot> result = strategy.select(List.of(noLang, withLang), "user");

        assertThat(result.get(0).name()).isEqualTo("with-lang");
    }

    private RepositorySnapshot repo(String name, boolean fork, int size, String language,
                                    List<GithubRepositoryFile> files) {
        return new RepositorySnapshot(name, name, "user/" + name, "user",
                "main", language, fork, size, files);
    }
}

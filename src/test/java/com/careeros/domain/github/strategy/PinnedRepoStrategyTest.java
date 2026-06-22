package com.careeros.domain.github.strategy;

import com.careeros.domain.github.client.GithubClient;
import com.careeros.domain.github.client.RepositorySnapshot;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PinnedRepoStrategyTest {

    @Mock GithubClient githubClient;

    PinnedRepoStrategy strategy;

    @BeforeEach
    void setUp() {
        strategy = new PinnedRepoStrategy(githubClient, 6);
    }

    @Test
    void select_pinnedNamesFound_returnsMatchingRepos() {
        when(githubClient.fetchPinnedRepositoryNames("leebeanbin", null))
                .thenReturn(List.of("careerOS", "beanllm"));

        List<RepositorySnapshot> allRepos = List.of(
                repo("careerOS"), repo("beanllm"), repo("dinobot")
        );

        List<RepositorySnapshot> result = strategy.select(allRepos, "leebeanbin");

        assertThat(result).hasSize(2);
        assertThat(result.stream().map(RepositorySnapshot::name))
                .containsExactlyInAnyOrder("careerOS", "beanllm");
    }

    @Test
    void select_noPinnedNames_returnsEmpty() {
        when(githubClient.fetchPinnedRepositoryNames("leebeanbin", null))
                .thenReturn(List.of());

        List<RepositorySnapshot> result = strategy.select(List.of(repo("careerOS")), "leebeanbin");

        assertThat(result).isEmpty();
    }

    @Test
    void select_pinnedMax_limitsResult() {
        when(githubClient.fetchPinnedRepositoryNames("leebeanbin", null))
                .thenReturn(List.of("r1", "r2", "r3", "r4", "r5", "r6", "r7"));

        List<RepositorySnapshot> allRepos = IntStream.rangeClosed(1, 7)
                .mapToObj(i -> repo("r" + i))
                .collect(Collectors.toList());

        PinnedRepoStrategy smallMax = new PinnedRepoStrategy(githubClient, 3);
        List<RepositorySnapshot> result = smallMax.select(allRepos, "leebeanbin");

        assertThat(result).hasSize(3);
    }

    @Test
    void select_caseInsensitiveMatch() {
        when(githubClient.fetchPinnedRepositoryNames("leebeanbin", null))
                .thenReturn(List.of("CareerOS"));

        List<RepositorySnapshot> allRepos = List.of(repo("careeros"));

        List<RepositorySnapshot> result = strategy.select(allRepos, "leebeanbin");

        assertThat(result).hasSize(1);
        assertThat(result.get(0).name()).isEqualTo("careeros");
    }

    @Test
    void select_pinnedNameNotInAllRepos_silentlyIgnored() {
        when(githubClient.fetchPinnedRepositoryNames("leebeanbin", null))
                .thenReturn(List.of("deleted-repo", "careerOS"));

        List<RepositorySnapshot> allRepos = List.of(repo("careerOS"));

        List<RepositorySnapshot> result = strategy.select(allRepos, "leebeanbin");

        assertThat(result).hasSize(1);
        assertThat(result.get(0).name()).isEqualTo("careerOS");
    }

    private RepositorySnapshot repo(String name) {
        return new RepositorySnapshot(name, name, "user/" + name, "user",
                "main", "Java", false, 500, List.of());
    }
}

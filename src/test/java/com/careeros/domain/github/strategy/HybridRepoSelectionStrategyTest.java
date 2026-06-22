package com.careeros.domain.github.strategy;

import com.careeros.domain.github.client.GithubRepositoryFile;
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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class HybridRepoSelectionStrategyTest {

    @Mock PinnedRepoStrategy pinnedRepoStrategy;
    @Mock HeuristicRepoStrategy heuristicRepoStrategy;

    HybridRepoSelectionStrategy strategy;

    @BeforeEach
    void setUp() {
        strategy = new HybridRepoSelectionStrategy(pinnedRepoStrategy, heuristicRepoStrategy);
    }

    @Test
    void select_withDesignatedRepos_designatedComesFirst() {
        List<RepositorySnapshot> allRepos = List.of(repo("careerOS"), repo("openFinance"), repo("dinobot"));
        when(pinnedRepoStrategy.select(any(), any())).thenReturn(List.of(repo("openFinance")));
        when(heuristicRepoStrategy.select(any(), any())).thenReturn(List.of(repo("dinobot")));

        List<RepositorySnapshot> result = strategy.select(allRepos, "leebeanbin", List.of("careerOS"));

        assertThat(result.get(0).name()).isEqualTo("careerOS");
        assertThat(result).hasSize(3);
    }

    @Test
    void select_moreThan15Available_limitsTo15() {
        List<RepositorySnapshot> allRepos = IntStream.rangeClosed(1, 20)
                .mapToObj(i -> repo("repo-" + i))
                .collect(Collectors.toList());
        when(pinnedRepoStrategy.select(any(), any())).thenReturn(allRepos.subList(0, 10));
        when(heuristicRepoStrategy.select(any(), any())).thenReturn(allRepos.subList(10, 20));

        List<RepositorySnapshot> result = strategy.select(allRepos, "leebeanbin", List.of());

        assertThat(result).hasSize(15);
    }

    @Test
    void select_duplicateAcrossStrategies_deduped() {
        List<RepositorySnapshot> allRepos = List.of(repo("alpha"), repo("beta"));
        when(pinnedRepoStrategy.select(any(), any())).thenReturn(List.of(repo("alpha")));
        when(heuristicRepoStrategy.select(any(), any()))
                .thenReturn(List.of(repo("alpha"), repo("beta")));

        List<RepositorySnapshot> result = strategy.select(allRepos, "leebeanbin", List.of());

        assertThat(result).hasSize(2);
        long distinctCount = result.stream().map(RepositorySnapshot::name).distinct().count();
        assertThat(distinctCount).isEqualTo(2);
    }

    @Test
    void select_noPinnedRepos_heuristicFills() {
        List<RepositorySnapshot> allRepos = List.of(repo("alpha"), repo("beta"));
        when(pinnedRepoStrategy.select(any(), any())).thenReturn(List.of());
        when(heuristicRepoStrategy.select(any(), any()))
                .thenReturn(List.of(repo("alpha"), repo("beta")));

        List<RepositorySnapshot> result = strategy.select(allRepos, "leebeanbin", List.of());

        assertThat(result).hasSize(2);
    }

    @Test
    void select_userDesignatedAlreadyPinned_noDoubleCount() {
        List<RepositorySnapshot> allRepos = List.of(repo("careerOS"), repo("beanllm"));
        when(pinnedRepoStrategy.select(any(), any())).thenReturn(List.of(repo("careerOS")));
        when(heuristicRepoStrategy.select(any(), any())).thenReturn(List.of());

        List<RepositorySnapshot> result = strategy.select(allRepos, "leebeanbin", List.of("careerOS"));

        assertThat(result).hasSize(1);
        assertThat(result.get(0).name()).isEqualTo("careerOS");
    }

    private RepositorySnapshot repo(String name) {
        return new RepositorySnapshot(name, name, "user/" + name, "user",
                "main", "Java", false, 500, List.of());
    }
}

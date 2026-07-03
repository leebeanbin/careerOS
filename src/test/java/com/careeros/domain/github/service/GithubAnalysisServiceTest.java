package com.careeros.domain.github.service;

import com.careeros.domain.candidate.entity.EvidenceStrength;
import com.careeros.domain.github.client.GithubClient;
import com.careeros.domain.github.client.GithubRepositoryFile;
import com.careeros.domain.github.client.RepositorySnapshot;
import com.careeros.domain.github.entity.*;
import com.careeros.domain.github.event.GithubSyncedEvent;
import com.careeros.domain.github.repository.GithubProfileRepository;
import com.careeros.domain.github.repository.GithubRepositoryAnalysisRepository;
import com.careeros.domain.github.repository.GithubSyncStatusRepository;
import com.careeros.global.security.AesTokenEncryptor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GithubAnalysisServiceTest {

    @Mock GithubClient githubClient;
    @Mock GithubProfileRepository profileRepository;
    @Mock GithubRepositoryAnalysisRepository analysisRepository;
    @Mock GithubSyncStatusRepository syncStatusRepository;
    @Mock RepositoryFilter repositoryFilter;
    @Mock RepositoryFileAnalyzer analyzer;
    @Mock AiRepoAnalyzer aiRepoAnalyzer;
    @Mock AesTokenEncryptor aesTokenEncryptor;
    @Mock ApplicationEventPublisher eventPublisher;

    GithubAnalysisServiceImpl service;

    GithubSyncStatus syncStatus;
    GithubProfile profile;

    @BeforeEach
    void setUp() {
        service = new GithubAnalysisServiceImpl(
                githubClient, profileRepository, analysisRepository,
                syncStatusRepository, repositoryFilter, List.of(analyzer),
                aiRepoAnalyzer, aesTokenEncryptor, eventPublisher, Runnable::run);

        syncStatus = GithubSyncStatus.queued(1L);
        setField(syncStatus, "id", "sync-1");

        profile = GithubProfile.createPublic(1L, "testuser");

        when(syncStatusRepository.getByIdOrThrow("sync-1")).thenReturn(syncStatus);
        when(syncStatusRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(profileRepository.getByUserIdOrThrow(1L)).thenReturn(profile);
        when(profileRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        lenient().when(aiRepoAnalyzer.analyze(any(), any())).thenReturn(AiRepoAnalyzer.Result.empty());
    }

    @Test
    void runSync_includedRepo_analyzesAndSavesSkills() {
        RepositorySnapshot snapshot = new RepositorySnapshot("42", "my-repo", "user/my-repo",
                "testuser", "main", "Java", false, 100, List.of());
        List<GithubRepositoryFile> files = List.of(new GithubRepositoryFile("build.gradle", "content", "sha1"));

        when(githubClient.fetchRepositories("testuser", null)).thenReturn(List.of(snapshot));
        when(repositoryFilter.shouldInclude(snapshot)).thenReturn(true);
        when(analysisRepository.findAllByUserId(1L)).thenReturn(List.of());
        when(githubClient.fetchRepositoryFiles(null, "testuser", "my-repo")).thenReturn(files);
        when(analyzer.analyze("user/my-repo", files))
                .thenReturn(List.of(new RepositoryFileAnalyzer.SkillFinding("Spring Boot", EvidenceStrength.STRONG)));
        when(analysisRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.runSync(1L, "sync-1", false);

        ArgumentCaptor<GithubRepositoryAnalysis> captor = ArgumentCaptor.forClass(GithubRepositoryAnalysis.class);
        verify(analysisRepository).save(captor.capture());
        assertThat(captor.getValue().getSkills()).contains("Spring Boot");
        assertThat(captor.getValue().getAnalysisStatus()).isEqualTo(AnalysisStatus.ANALYZED);

        verify(eventPublisher).publishEvent(any(GithubSyncedEvent.class));
        assertThat(syncStatus.getAnalyzedCount()).isEqualTo(1);
        assertThat(syncStatus.getStatus()).isEqualTo(SyncStatus.COMPLETED);
    }

    @Test
    void runSync_excludedByFilter_incrementsExcludedCount() {
        RepositorySnapshot snapshot = new RepositorySnapshot("1", "fork-repo", "user/fork-repo",
                "user", "main", "HTML", true, 10, List.of());

        when(githubClient.fetchRepositories("testuser", null)).thenReturn(List.of(snapshot));
        when(repositoryFilter.shouldInclude(snapshot)).thenReturn(false);
        when(analysisRepository.findAllByUserId(1L)).thenReturn(List.of());

        service.runSync(1L, "sync-1", false);

        assertThat(syncStatus.getExcludedCount()).isEqualTo(1);
        assertThat(syncStatus.getAnalyzedCount()).isEqualTo(0);
        verify(analysisRepository, never()).save(any());
    }

    @Test
    void runSync_unchangedContentHash_marksSkipped() {
        RepositorySnapshot snapshot = new RepositorySnapshot("99", "stable-repo", "user/stable-repo",
                "user", "main", "Java", false, 50, List.of());
        List<GithubRepositoryFile> files = List.of(new GithubRepositoryFile("build.gradle", "content", "abc123"));

        GithubRepositoryAnalysis existing = GithubRepositoryAnalysis.create(1L, "99", "stable-repo", "user/stable-repo");
        // pre-set contentHash to match what computeContentHash would return for "abc123"
        // We'll use force=false and verify it skips when hash matches
        existing.markAnalyzed(Map.of("Java", EvidenceStrength.MODERATE), computeHashOf("abc123"));

        when(githubClient.fetchRepositories("testuser", null)).thenReturn(List.of(snapshot));
        when(repositoryFilter.shouldInclude(snapshot)).thenReturn(true);
        when(analysisRepository.findAllByUserId(1L)).thenReturn(List.of(existing));
        when(githubClient.fetchRepositoryFiles(null, "user", "stable-repo")).thenReturn(files);
        when(analysisRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.runSync(1L, "sync-1", false);

        assertThat(syncStatus.getSkippedCount()).isEqualTo(1);
        verify(analyzer, never()).analyze(any(), any());
    }

    @Test
    void runSync_force_reAnalyzesEvenIfUnchanged() {
        RepositorySnapshot snapshot = new RepositorySnapshot("55", "repo", "user/repo",
                "user", "main", "Java", false, 50, List.of());
        List<GithubRepositoryFile> files = List.of(new GithubRepositoryFile("build.gradle", "x", "sha-x"));

        GithubRepositoryAnalysis existing = GithubRepositoryAnalysis.create(1L, "55", "repo", "user/repo");
        existing.markAnalyzed(Map.of("Java", EvidenceStrength.MODERATE), computeHashOf("sha-x"));

        when(githubClient.fetchRepositories("testuser", null)).thenReturn(List.of(snapshot));
        when(repositoryFilter.shouldInclude(snapshot)).thenReturn(true);
        when(analysisRepository.findAllByUserId(1L)).thenReturn(List.of(existing));
        when(githubClient.fetchRepositoryFiles(null, "user", "repo")).thenReturn(files);
        when(analyzer.analyze(any(), any())).thenReturn(List.of(new RepositoryFileAnalyzer.SkillFinding("Gradle", EvidenceStrength.STRONG)));
        when(analysisRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.runSync(1L, "sync-1", true);

        assertThat(syncStatus.getAnalyzedCount()).isEqualTo(1);
        assertThat(syncStatus.getSkippedCount()).isEqualTo(0);
        verify(analyzer).analyze(any(), any());
    }

    @Test
    void runSync_rubricScores_storedOnAnalysis() {
        RepositorySnapshot snapshot = new RepositorySnapshot("66", "scored", "user/scored",
                "user", "main", "Java", false, 40, List.of());
        List<GithubRepositoryFile> files = List.of(new GithubRepositoryFile("README.md", "# app", "sha-s"));

        when(githubClient.fetchRepositories("testuser", null)).thenReturn(List.of(snapshot));
        when(repositoryFilter.shouldInclude(snapshot)).thenReturn(true);
        when(analysisRepository.findAllByUserId(1L)).thenReturn(List.of());
        when(githubClient.fetchRepositoryFiles(null, "user", "scored")).thenReturn(files);
        when(analyzer.analyze(any(), any())).thenReturn(List.of());
        when(aiRepoAnalyzer.analyze(any(), any())).thenReturn(new AiRepoAnalyzer.Result(
                List.of(),
                List.of(new GithubRepositoryAnalysis.RubricScore("Testing", 2, "only context test"))));
        when(analysisRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.runSync(1L, "sync-1", false);

        ArgumentCaptor<GithubRepositoryAnalysis> captor = ArgumentCaptor.forClass(GithubRepositoryAnalysis.class);
        verify(analysisRepository).save(captor.capture());
        assertThat(captor.getValue().getRubricScores()).hasSize(1);
        assertThat(captor.getValue().getRubricScores().get(0).category()).isEqualTo("Testing");
        assertThat(captor.getValue().getRubricScores().get(0).score()).isEqualTo(2);
    }

    @Test
    void runSync_treePaths_reachAnalyzersAsPathOnlyEntries() {
        RepositorySnapshot snapshot = new RepositorySnapshot("88", "tree-repo", "user/tree-repo",
                "user", "main", "Java", false, 40, List.of());
        List<GithubRepositoryFile> files = List.of(new GithubRepositoryFile("README.md", "# app", "sha-r"));

        when(githubClient.fetchRepositories("testuser", null)).thenReturn(List.of(snapshot));
        when(repositoryFilter.shouldInclude(snapshot)).thenReturn(true);
        when(analysisRepository.findAllByUserId(1L)).thenReturn(List.of());
        when(githubClient.fetchRepositoryTree(null, "user", "tree-repo", "main"))
                .thenReturn(List.of("README.md", "src/test/java/AppTest.java"));
        // tree-first: only README.md exists among TARGET_FILES, so only it is fetched
        when(githubClient.fetchRepositoryFiles(null, "user", "tree-repo", List.of("README.md")))
                .thenReturn(files);
        when(analyzer.analyze(any(), any())).thenReturn(List.of());
        when(analysisRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.runSync(1L, "sync-1", false);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<GithubRepositoryFile>> filesCaptor = ArgumentCaptor.forClass(List.class);
        verify(analyzer).analyze(eq("user/tree-repo"), filesCaptor.capture());
        List<GithubRepositoryFile> analyzed = filesCaptor.getValue();
        // README fetched with content, test path appended content-null, no duplicate README
        assertThat(analyzed).hasSize(2);
        assertThat(analyzed).anyMatch(f -> f.path().equals("src/test/java/AppTest.java") && f.content() == null);
    }

    @Test
    void runSync_multipleAnalyzers_takesStrongestStrength() {
        RepositoryFileAnalyzer weakAnalyzer = mock(RepositoryFileAnalyzer.class);
        RepositoryFileAnalyzer strongAnalyzer = mock(RepositoryFileAnalyzer.class);
        GithubAnalysisServiceImpl multiService = new GithubAnalysisServiceImpl(
                githubClient, profileRepository, analysisRepository,
                syncStatusRepository, repositoryFilter, List.of(weakAnalyzer, strongAnalyzer),
                aiRepoAnalyzer, aesTokenEncryptor, eventPublisher, Runnable::run);

        RepositorySnapshot snapshot = new RepositorySnapshot("77", "dual", "user/dual",
                "user", "main", "Java", false, 30, List.of());
        List<GithubRepositoryFile> files = List.of(new GithubRepositoryFile("Dockerfile", "FROM x", "sha-d"));

        when(githubClient.fetchRepositories("testuser", null)).thenReturn(List.of(snapshot));
        when(repositoryFilter.shouldInclude(snapshot)).thenReturn(true);
        when(analysisRepository.findAllByUserId(1L)).thenReturn(List.of());
        when(githubClient.fetchRepositoryFiles(null, "user", "dual")).thenReturn(files);
        when(weakAnalyzer.analyze(any(), any()))
                .thenReturn(List.of(new RepositoryFileAnalyzer.SkillFinding("Docker", EvidenceStrength.WEAK)));
        when(strongAnalyzer.analyze(any(), any()))
                .thenReturn(List.of(new RepositoryFileAnalyzer.SkillFinding("Docker", EvidenceStrength.STRONG)));
        when(analysisRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        multiService.runSync(1L, "sync-1", false);

        ArgumentCaptor<GithubRepositoryAnalysis> captor = ArgumentCaptor.forClass(GithubRepositoryAnalysis.class);
        verify(analysisRepository).save(captor.capture());
        assertThat(captor.getValue().getStrengthFor("Docker")).isEqualTo(EvidenceStrength.STRONG);
    }

    private String computeHashOf(String sha) {
        return com.careeros.global.common.ContentHash.sha256(sha);
    }

    private void setField(Object target, String fieldName, Object value) {
        try {
            Field f = target.getClass().getDeclaredField(fieldName);
            f.setAccessible(true);
            f.set(target, value);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}

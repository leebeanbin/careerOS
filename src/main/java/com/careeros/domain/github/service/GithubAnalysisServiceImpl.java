package com.careeros.domain.github.service;

import com.careeros.domain.github.client.GithubClient;
import com.careeros.domain.github.client.GithubRepositoryFile;
import com.careeros.domain.github.client.RepositorySnapshot;
import com.careeros.domain.github.entity.GithubProfile;
import com.careeros.domain.github.entity.GithubRepositoryAnalysis;
import com.careeros.domain.github.entity.GithubSyncStatus;
import com.careeros.domain.github.event.GithubSyncFailedEvent;
import com.careeros.domain.github.event.GithubSyncedEvent;
import com.careeros.domain.github.repository.GithubProfileRepository;
import com.careeros.domain.github.repository.GithubRepositoryAnalysisRepository;
import com.careeros.domain.github.repository.GithubSyncStatusRepository;
import com.careeros.global.security.AesTokenEncryptor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import com.careeros.domain.candidate.entity.EvidenceStrength;
import com.careeros.global.common.ContentHash;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class GithubAnalysisServiceImpl implements GithubAnalysisService {

    private final GithubClient githubClient;
    private final GithubProfileRepository profileRepository;
    private final GithubRepositoryAnalysisRepository analysisRepository;
    private final GithubSyncStatusRepository syncStatusRepository;
    private final RepositoryFilter repositoryFilter;
    private final List<RepositoryFileAnalyzer> analyzers;
    private final AiRepoAnalyzer aiRepoAnalyzer;
    private final AesTokenEncryptor aesTokenEncryptor;
    private final ApplicationEventPublisher eventPublisher;
    @Qualifier("githubAnalysisExecutor")
    private final Executor githubAnalysisExecutor;

    @Override
    public void runSync(Long userId, String syncId, boolean force) {
        GithubSyncStatus syncStatus = syncStatusRepository.getByIdOrThrow(syncId);
        syncStatus.start();
        syncStatusRepository.save(syncStatus);

        try {
            GithubProfile profile = profileRepository.getByUserIdOrThrow(userId);
            String token = profile.hasOAuthToken()
                    ? aesTokenEncryptor.decrypt(profile.getEncryptedToken())
                    : null;

            List<RepositorySnapshot> snapshots = githubClient.fetchRepositories(profile.getUsername(), token);

            // B-2: bulk-load existing analyses once; avoids N+1 per-repo DB reads
            Map<String, GithubRepositoryAnalysis> existingByRepoId = analysisRepository.findAllByUserId(userId).stream()
                    .collect(Collectors.toMap(GithubRepositoryAnalysis::getGithubRepositoryId, a -> a));

            // B-3: parallel repo analysis on a dedicated bounded pool — LLM/HTTP-heavy
            // work on the JVM-wide commonPool would stall unrelated parallel work
            List<CompletableFuture<RepositoryOutcome>> futures = snapshots.stream()
                    .map(snapshot -> CompletableFuture.supplyAsync(
                            () -> analyzeWithFallback(userId, snapshot, token, existingByRepoId, force),
                            githubAnalysisExecutor))
                    .toList();

            futures.stream().map(CompletableFuture::join).forEach(outcome -> {
                switch (outcome) {
                    case ANALYZED  -> syncStatus.incrementAnalyzed();
                    case SKIPPED   -> syncStatus.incrementSkipped();
                    case EXCLUDED  -> syncStatus.incrementExcluded();
                    case FAILED    -> syncStatus.incrementFailed();
                }
            });

            syncStatus.complete();
            syncStatusRepository.save(syncStatus);

            profile.markSynced();
            profileRepository.save(profile);

            eventPublisher.publishEvent(new GithubSyncedEvent(syncId, userId, syncStatus.getAnalyzedCount()));
            log.info("GitHub sync completed: userId={} syncId={} analyzed={}", userId, syncId, syncStatus.getAnalyzedCount());

        } catch (Exception e) {
            log.error("GitHub sync failed: userId={} syncId={}", userId, syncId, e);
            syncStatus.fail(e.getMessage());
            syncStatusRepository.save(syncStatus);
            eventPublisher.publishEvent(new GithubSyncFailedEvent(syncId, userId, e.getMessage()));
        }
    }

    private enum RepositoryOutcome { ANALYZED, SKIPPED, EXCLUDED, FAILED }

    private RepositoryOutcome analyzeWithFallback(Long userId, RepositorySnapshot snapshot,
                                                   String token, Map<String, GithubRepositoryAnalysis> existing,
                                                   boolean force) {
        try {
            return analyzeRepository(userId, snapshot, token, existing, force);
        } catch (Exception e) {
            log.error("Repository analysis failed: repoId={} fullName={}", snapshot.repositoryId(), snapshot.fullName(), e);
            try {
                GithubRepositoryAnalysis analysis = existing.getOrDefault(snapshot.repositoryId(),
                        GithubRepositoryAnalysis.create(userId, snapshot.repositoryId(), snapshot.name(), snapshot.fullName()));
                analysis.markFailed();
                analysisRepository.save(analysis);
            } catch (Exception saveEx) {
                log.error("Failed to persist failed analysis state: fullName={}", snapshot.fullName(), saveEx);
            }
            return RepositoryOutcome.FAILED;
        }
    }

    private RepositoryOutcome analyzeRepository(Long userId, RepositorySnapshot snapshot,
                                                 String token, Map<String, GithubRepositoryAnalysis> existing,
                                                 boolean force) {
        if (!repositoryFilter.shouldInclude(snapshot)) {
            return RepositoryOutcome.EXCLUDED;
        }

        GithubRepositoryAnalysis analysis = existing.getOrDefault(snapshot.repositoryId(),
                GithubRepositoryAnalysis.create(userId, snapshot.repositoryId(), snapshot.name(), snapshot.fullName()));

        if (!analysis.isIncluded()) {
            analysisRepository.save(analysis);
            return RepositoryOutcome.EXCLUDED;
        }

        // tree first: only fetch target files that actually exist — skips the
        // 404 GETs for the ~8 of 12 target files a typical repo doesn't have
        List<String> treePaths = githubClient.fetchRepositoryTree(
                token, snapshot.owner(), snapshot.name(), snapshot.defaultBranch());
        List<GithubRepositoryFile> files = treePaths.isEmpty()
                ? githubClient.fetchRepositoryFiles(token, snapshot.owner(), snapshot.name())
                : githubClient.fetchRepositoryFiles(token, snapshot.owner(), snapshot.name(),
                        presentTargetFiles(treePaths));
        files = appendTreePaths(files, treePaths);
        String contentHash = computeContentHash(files);

        if (!force && analysis.isUnchanged(contentHash)) {
            analysis.markSkipped();
            analysisRepository.save(analysis);
            return RepositoryOutcome.SKIPPED;
        }

        Map<String, EvidenceStrength> skills = runAnalyzers(snapshot.fullName(), files);
        AiRepoAnalyzer.Result ai = aiRepoAnalyzer.analyze(snapshot.fullName(), files);
        ai.skillFindings().forEach(f -> skills.merge(f.skillName(), f.strength(),
                (a, b) -> a.ordinal() <= b.ordinal() ? a : b));
        analysis.markAnalyzed(skills, contentHash);
        analysis.applyRubric(ai.rubrics());
        analysisRepository.save(analysis);
        return RepositoryOutcome.ANALYZED;
    }

    private Map<String, EvidenceStrength> runAnalyzers(String fullName, List<GithubRepositoryFile> files) {
        Map<String, EvidenceStrength> result = new LinkedHashMap<>();
        analyzers.stream()
                .flatMap(a -> a.analyze(fullName, files).stream())
                .forEach(f -> result.merge(f.skillName(), f.strength(),
                        (a, b) -> a.ordinal() <= b.ordinal() ? a : b));  // keep strongest
        return result;
    }

    private List<String> presentTargetFiles(List<String> treePaths) {
        Set<String> tree = new java.util.HashSet<>(treePaths);
        return com.careeros.domain.github.client.GithubRestClient.TARGET_FILES.stream()
                .filter(tree::contains)
                .toList();
    }

    /** Adds path-only entries (null content) for tree paths not covered by fetched files,
     *  so path-based analyzers (TestCodeAnalyzer, StructureAnalyzer) see the full repo structure. */
    private List<GithubRepositoryFile> appendTreePaths(List<GithubRepositoryFile> files, List<String> treePaths) {
        if (treePaths.isEmpty()) return files;
        Set<String> fetched = files.stream().map(GithubRepositoryFile::path).collect(Collectors.toSet());
        List<GithubRepositoryFile> combined = new ArrayList<>(files);
        treePaths.stream()
                .filter(p -> !fetched.contains(p))
                .map(p -> new GithubRepositoryFile(p, null, null))
                .forEach(combined::add);
        return combined;
    }

    private String computeContentHash(List<GithubRepositoryFile> files) {
        // path fallback for tree-only entries: structure changes must also invalidate the hash
        String concat = files.stream()
                .map(f -> f.sha() != null ? f.sha() : f.path())
                .collect(Collectors.joining(","));
        return ContentHash.sha256(concat);
    }
}

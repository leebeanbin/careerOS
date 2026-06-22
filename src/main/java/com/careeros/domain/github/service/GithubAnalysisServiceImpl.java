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
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import java.util.List;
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
    private final AesTokenEncryptor aesTokenEncryptor;
    private final ApplicationEventPublisher eventPublisher;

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

            for (RepositorySnapshot snapshot : snapshots) {
                processRepositoryWithFallback(userId, snapshot, token, syncStatus, force);
            }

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

    private void processRepositoryWithFallback(Long userId, RepositorySnapshot snapshot,
                                               String token, GithubSyncStatus syncStatus, boolean force) {
        try {
            processRepository(userId, snapshot, token, syncStatus, force);
        } catch (Exception e) {
            log.error("Repository analysis failed: repoId={} fullName={}", snapshot.repositoryId(), snapshot.fullName(), e);
            try {
                GithubRepositoryAnalysis analysis = analysisRepository
                        .findByUserIdAndGithubRepositoryId(userId, snapshot.repositoryId())
                        .orElseGet(() -> GithubRepositoryAnalysis.create(userId, snapshot.repositoryId(), snapshot.name(), snapshot.fullName()));
                analysis.markFailed();
                analysisRepository.save(analysis);
            } catch (Exception saveEx) {
                log.error("Failed to persist failed analysis state: fullName={}", snapshot.fullName(), saveEx);
            }
            syncStatus.incrementFailed();
        }
    }

    private void processRepository(Long userId, RepositorySnapshot snapshot,
                                   String token, GithubSyncStatus syncStatus, boolean force) {
        if (!repositoryFilter.shouldInclude(snapshot)) {
            syncStatus.incrementExcluded();
            return;
        }

        GithubRepositoryAnalysis analysis = analysisRepository
                .findByUserIdAndGithubRepositoryId(userId, snapshot.repositoryId())
                .orElseGet(() -> GithubRepositoryAnalysis.create(userId, snapshot.repositoryId(), snapshot.name(), snapshot.fullName()));

        if (!analysis.isIncluded()) {
            syncStatus.incrementExcluded();
            analysisRepository.save(analysis);
            return;
        }

        List<GithubRepositoryFile> files = githubClient.fetchRepositoryFiles(token, snapshot.owner(), snapshot.name());
        String contentHash = computeContentHash(files);

        if (!force && analysis.isUnchanged(contentHash)) {
            analysis.markSkipped();
            syncStatus.incrementSkipped();
            analysisRepository.save(analysis);
            return;
        }

        List<String> skills = runAnalyzers(snapshot.fullName(), files);
        analysis.markAnalyzed(skills, contentHash);
        syncStatus.incrementAnalyzed();
        analysisRepository.save(analysis);
    }

    private List<String> runAnalyzers(String fullName, List<GithubRepositoryFile> files) {
        return analyzers.stream()
                .flatMap(a -> a.analyze(fullName, files).stream())
                .map(RepositoryFileAnalyzer.SkillFinding::skillName)
                .distinct()
                .toList();
    }

    private String computeContentHash(List<GithubRepositoryFile> files) {
        String concat = files.stream()
                .map(f -> f.sha() != null ? f.sha() : "")
                .collect(Collectors.joining(","));
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(concat.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(hash);
        } catch (NoSuchAlgorithmException e) {
            return concat;
        }
    }
}

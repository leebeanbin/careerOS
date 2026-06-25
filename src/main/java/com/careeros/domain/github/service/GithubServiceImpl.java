package com.careeros.domain.github.service;

import com.careeros.domain.github.client.GithubClient;
import com.careeros.domain.github.dto.GithubDto;
import com.careeros.domain.github.entity.GithubProfile;
import com.careeros.domain.github.entity.GithubRepositoryAnalysis;
import com.careeros.domain.github.entity.GithubSyncStatus;
import com.careeros.domain.github.event.GithubConnectedEvent;
import com.careeros.domain.github.event.GithubDisconnectedEvent;
import com.careeros.domain.github.event.GithubSyncStartedEvent;
import com.careeros.domain.github.repository.GithubProfileRepository;
import com.careeros.domain.github.repository.GithubRepositoryAnalysisRepository;
import com.careeros.domain.github.repository.GithubSyncStatusRepository;
import com.careeros.global.common.RedisQueueConsumer;
import com.careeros.global.exception.DomainException;
import com.careeros.global.exception.ErrorCode;
import com.careeros.global.lock.DistributedLock;
import com.careeros.global.security.AesTokenEncryptor;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class GithubServiceImpl implements GithubService {

    private final GithubClient githubClient;
    private final GithubProfileRepository profileRepository;
    private final GithubSyncStatusRepository syncStatusRepository;
    private final GithubRepositoryAnalysisRepository analysisRepository;
    private final AesTokenEncryptor aesTokenEncryptor;
    private final RedisQueueConsumer redisQueueConsumer;
    private final ObjectMapper objectMapper;
    private final ApplicationEventPublisher eventPublisher;

    @Value("${app.queue.github-sync}")
    private String syncQueueKey;

    // TODO [P2]: GitHub API calls (exchangeCodeForToken, fetchUserProfile) run inside @Transactional.
    //  If the API is slow, the DB connection is held for the full duration. Extract API calls before
    //  opening the transaction: call GitHub first, then open a short tx for DB writes only.
    @Override
    @Transactional
    public GithubDto.ConnectResponse connectByOAuth(Long userId, String code) {
        String token = githubClient.exchangeCodeForToken(code);
        GithubClient.GithubUserProfile githubUser = githubClient.fetchUserProfile(token);
        String encryptedToken = aesTokenEncryptor.encrypt(token);

        GithubProfile profile = profileRepository.findByUserId(userId)
                .map(existing -> {
                    existing.reconnectOAuth(githubUser.login(), encryptedToken);
                    return existing;
                })
                .orElseGet(() -> GithubProfile.createOAuth(userId, githubUser.login(), encryptedToken));

        GithubProfile saved = profileRepository.save(profile);
        eventPublisher.publishEvent(new GithubConnectedEvent(userId, saved.getId(), saved.getUsername()));
        return new GithubDto.ConnectResponse(saved.getId(), saved.getUsername(), true);
    }

    @Override
    @Transactional
    public GithubDto.ConnectResponse connectByUsername(Long userId, String username) {
        GithubProfile profile = profileRepository.findByUserId(userId)
                .orElseGet(() -> GithubProfile.createPublic(userId, username));

        GithubProfile saved = profileRepository.save(profile);
        eventPublisher.publishEvent(new GithubConnectedEvent(userId, saved.getId(), saved.getUsername()));
        return new GithubDto.ConnectResponse(saved.getId(), saved.getUsername(), false);
    }

    @Override
    @Transactional
    public void disconnect(Long userId) {
        GithubProfile profile = profileRepository.getByUserIdOrThrow(userId);
        profile.disconnect();
        GithubProfile saved = profileRepository.save(profile);
        eventPublisher.publishEvent(new GithubDisconnectedEvent(userId, saved.getId()));
    }

    @Override
    @Transactional(readOnly = true)
    public GithubDto.ProfileResponse getProfile(Long userId) {
        GithubProfile profile = profileRepository.getByUserIdOrThrow(userId);
        return new GithubDto.ProfileResponse(
                profile.getId(),
                profile.getUsername(),
                profile.isConnectedByOAuth(),
                profile.getConnectedAt(),
                profile.getLastSyncedAt()
        );
    }

    @Override
    @DistributedLock(key = "'lock:github-sync:' + #userId", leaseTime = 30000)
    @Transactional
    public GithubDto.SyncResponse startSync(Long userId, boolean force) {
        profileRepository.getByUserIdOrThrow(userId); // validate connected

        if (!force && syncStatusRepository.existsActiveByUserId(userId)) {
            throw new DomainException(ErrorCode.GITHUB_SYNC_ALREADY_RUNNING);
        }

        GithubSyncStatus syncStatus = GithubSyncStatus.queued(userId);
        GithubSyncStatus saved = syncStatusRepository.save(syncStatus);

        enqueueSyncMessage(userId, saved.syncId(), force);
        eventPublisher.publishEvent(new GithubSyncStartedEvent(saved.syncId(), userId));

        return new GithubDto.SyncResponse(saved.syncId(), saved.getStatus());
    }

    @Override
    @Transactional(readOnly = true)
    public GithubDto.SyncStatusResponse getSyncStatus(Long userId, String syncId) {
        GithubSyncStatus syncStatus = syncStatusRepository.getByIdOrThrow(syncId);
        syncStatus.assertOwnership(userId);
        return new GithubDto.SyncStatusResponse(
                syncStatus.syncId(),
                syncStatus.getStatus(),
                syncStatus.getAnalyzedCount(),
                syncStatus.getSkippedCount(),
                syncStatus.getFailedCount(),
                syncStatus.getExcludedCount(),
                syncStatus.getStartedAt(),
                syncStatus.getCompletedAt()
        );
    }

    @Override
    @Transactional(readOnly = true)
    public GithubDto.RepositoryListResponse listRepositories(Long userId) {
        List<GithubRepositoryAnalysis> analyses = analysisRepository.findAllByUserId(userId);
        List<GithubDto.RepositoryItem> items = analyses.stream()
                .map(a -> new GithubDto.RepositoryItem(
                        a.getGithubRepositoryId(),
                        a.getName(),
                        a.getFullName(),
                        a.isIncluded(),
                        a.getAnalysisStatus().name(),
                        a.getSkills() != null ? a.getSkills() : List.of()
                ))
                .toList();
        return new GithubDto.RepositoryListResponse(items);
    }

    @Override
    @Transactional
    public GithubDto.RepositoryUpdateResponse updateRepository(Long userId, String repositoryId, boolean included) {
        GithubRepositoryAnalysis analysis = analysisRepository
                .findByUserIdAndGithubRepositoryId(userId, repositoryId)
                .orElseThrow(() -> new DomainException(ErrorCode.RESOURCE_NOT_FOUND, "레포지토리를 찾을 수 없습니다."));

        analysis.setIncluded(included);
        analysisRepository.save(analysis);
        return new GithubDto.RepositoryUpdateResponse(repositoryId, included);
    }

    private void enqueueSyncMessage(Long userId, String syncId, boolean force) {
        try {
            var message = new SyncMessage(userId, syncId, force);
            redisQueueConsumer.enqueue(syncQueueKey, objectMapper.writeValueAsString(message));
        } catch (JsonProcessingException e) {
            log.error("Failed to enqueue github sync: userId={} syncId={}", userId, syncId, e);
        }
    }

    record SyncMessage(Long userId, String syncId, boolean force) {}
}

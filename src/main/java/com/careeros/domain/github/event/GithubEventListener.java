package com.careeros.domain.github.event;

import com.careeros.domain.audit.service.AuditService;
import com.careeros.domain.github.entity.GithubSyncStatus;
import com.careeros.domain.github.repository.GithubSyncStatusRepository;
import com.careeros.global.common.RedisQueueConsumer;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@RequiredArgsConstructor
@Slf4j
public class GithubEventListener {

    private final AuditService auditService;
    private final GithubSyncStatusRepository syncStatusRepository;
    private final RedisQueueConsumer redisQueueConsumer;
    private final ObjectMapper objectMapper;

    @Value("${app.queue.github-sync}")
    private String syncQueueKey;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async("eventExecutor")
    public void onGithubConnected(GithubConnectedEvent event) {
        log.debug("GitHub connected: userId={} username={}", event.userId(), event.username());
        auditService.recordActivity(event.userId(), "GITHUB_CONNECTED", "github_profile", event.profileId());
        enqueueSyncOnConnect(event.userId());
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async("eventExecutor")
    public void onGithubDisconnected(GithubDisconnectedEvent event) {
        log.debug("GitHub disconnected: userId={}", event.userId());
        auditService.recordActivity(event.userId(), "GITHUB_DISCONNECTED", "github_profile", event.profileId());
    }

    private void enqueueSyncOnConnect(Long userId) {
        try {
            GithubSyncStatus syncStatus = GithubSyncStatus.queued(userId);
            GithubSyncStatus saved = syncStatusRepository.save(syncStatus);

            record SyncMessage(Long userId, String syncId, boolean force) {}
            String payload = objectMapper.writeValueAsString(new SyncMessage(userId, saved.syncId(), false));
            redisQueueConsumer.enqueue(syncQueueKey, payload);
            log.debug("Auto-queued github sync on connect: userId={} syncId={}", userId, saved.syncId());
        } catch (JsonProcessingException e) {
            log.error("Failed to enqueue auto-sync on github connect: userId={}", userId, e);
        }
    }
}

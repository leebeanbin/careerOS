package com.careeros.domain.github.entity;

import com.careeros.global.exception.DomainException;
import com.careeros.global.exception.ErrorCode;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;
import java.util.UUID;

@Document(collection = "github_sync_statuses")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class GithubSyncStatus {

    @Id private String id;
    @Indexed private Long userId;
    private SyncStatus status;
    private int analyzedCount;
    private int skippedCount;
    private int failedCount;
    private int excludedCount;
    private LocalDateTime startedAt;
    private LocalDateTime completedAt;
    private String errorMessage;

    public static GithubSyncStatus queued(Long userId) {
        GithubSyncStatus s = new GithubSyncStatus();
        s.id = UUID.randomUUID().toString();
        s.userId = userId;
        s.status = SyncStatus.QUEUED;
        s.startedAt = LocalDateTime.now();
        return s;
    }

    public void start() {
        this.status = SyncStatus.IN_PROGRESS;
    }

    public void complete() {
        this.status = SyncStatus.COMPLETED;
        this.completedAt = LocalDateTime.now();
    }

    public void fail(String reason) {
        this.status = SyncStatus.FAILED;
        this.errorMessage = reason;
        this.completedAt = LocalDateTime.now();
    }

    public void incrementAnalyzed() { this.analyzedCount++; }
    public void incrementSkipped()  { this.skippedCount++; }
    public void incrementFailed()   { this.failedCount++; }
    public void incrementExcluded() { this.excludedCount++; }

    public void assertOwnership(Long requestUserId) {
        if (!this.userId.equals(requestUserId)) {
            throw new DomainException(ErrorCode.FORBIDDEN);
        }
    }

    public String syncId() { return id; }
}

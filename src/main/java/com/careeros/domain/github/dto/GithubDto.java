package com.careeros.domain.github.dto;

import com.careeros.domain.github.entity.SyncStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;
import java.util.List;

public class GithubDto {

    public record ConnectRequest(
            @NotBlank String mode,
            String code,
            String username
    ) {}

    public record ConnectResponse(
            String githubProfileId,
            String username,
            boolean connectedByOAuth
    ) {}

    public record SyncRequest(boolean force) {}

    public record SyncResponse(
            String syncId,
            SyncStatus status
    ) {}

    public record SyncStatusResponse(
            String syncId,
            SyncStatus status,
            int analyzedCount,
            int skippedCount,
            int failedCount,
            int excludedCount,
            LocalDateTime startedAt,
            LocalDateTime completedAt
    ) {}

    public record RepositoryListResponse(List<RepositoryItem> items) {}

    public record RepositoryItem(
            String repositoryId,
            String name,
            String fullName,
            boolean included,
            String analysisStatus,
            List<String> skills
    ) {}

    public record RepositoryUpdateRequest(boolean included) {}

    public record RepositoryUpdateResponse(String repositoryId, boolean included) {}

    public record ProfileResponse(
            String githubProfileId,
            String username,
            boolean connectedByOAuth,
            LocalDateTime connectedAt,
            LocalDateTime lastSyncedAt
    ) {}
}

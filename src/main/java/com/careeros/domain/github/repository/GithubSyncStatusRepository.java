package com.careeros.domain.github.repository;

import com.careeros.domain.github.entity.GithubSyncStatus;
import com.careeros.global.exception.DomainException;
import com.careeros.global.exception.ErrorCode;

import java.util.Optional;

public interface GithubSyncStatusRepository {
    GithubSyncStatus save(GithubSyncStatus status);
    Optional<GithubSyncStatus> findById(String syncId);
    boolean existsActiveByUserId(Long userId);

    default GithubSyncStatus getByIdOrThrow(String syncId) {
        return findById(syncId).orElseThrow(
                () -> new DomainException(ErrorCode.GITHUB_SYNC_NOT_FOUND, "Sync ID를 찾을 수 없습니다."));
    }
}

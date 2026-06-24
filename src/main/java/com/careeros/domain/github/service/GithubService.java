package com.careeros.domain.github.service;

import com.careeros.domain.github.dto.GithubDto;

public interface GithubService {
    GithubDto.ConnectResponse connectByOAuth(Long userId, String code);
    GithubDto.ConnectResponse connectByUsername(Long userId, String username);
    void disconnect(Long userId);
    GithubDto.ProfileResponse getProfile(Long userId);
    GithubDto.SyncResponse startSync(Long userId, boolean force);
    GithubDto.SyncStatusResponse getSyncStatus(Long userId, String syncId);
    GithubDto.RepositoryListResponse listRepositories(Long userId);
    GithubDto.RepositoryUpdateResponse updateRepository(Long userId, String repositoryId, boolean included);
}

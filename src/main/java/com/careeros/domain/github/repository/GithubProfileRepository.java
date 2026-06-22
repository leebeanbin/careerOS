package com.careeros.domain.github.repository;

import com.careeros.domain.github.entity.GithubProfile;
import com.careeros.global.exception.DomainException;
import com.careeros.global.exception.ErrorCode;

import java.util.Optional;

public interface GithubProfileRepository {
    GithubProfile save(GithubProfile profile);
    Optional<GithubProfile> findByUserId(Long userId);

    default GithubProfile getByUserIdOrThrow(Long userId) {
        return findByUserId(userId).orElseThrow(
                () -> new DomainException(ErrorCode.GITHUB_NOT_CONNECTED, "GitHub 연결 정보가 없습니다."));
    }
}

package com.careeros.domain.github.repository;

import com.careeros.domain.github.entity.GithubRepositoryAnalysis;
import com.careeros.global.exception.DomainException;
import com.careeros.global.exception.ErrorCode;

import java.util.List;
import java.util.Optional;

public interface GithubRepositoryAnalysisRepository {
    GithubRepositoryAnalysis save(GithubRepositoryAnalysis analysis);
    List<GithubRepositoryAnalysis> findAllByUserId(Long userId);
    Optional<GithubRepositoryAnalysis> findByUserIdAndGithubRepositoryId(Long userId, String githubRepositoryId);

    default GithubRepositoryAnalysis getByIdOrThrow(String id) {
        throw new DomainException(ErrorCode.RESOURCE_NOT_FOUND, "Repository analysis not found");
    }
}

package com.careeros.domain.match.repository;

import com.careeros.domain.match.entity.Match;
import com.careeros.global.exception.DomainException;
import com.careeros.global.exception.ErrorCode;

import java.util.List;
import java.util.Optional;

public interface MatchRepository {
    Match save(Match match);
    Optional<Match> findById(String id);
    Optional<Match> findByUserIdAndJobId(Long userId, String jobId);
    List<Match> findByUserId(Long userId);
    List<Match> findVisibleByUserId(Long userId);
    List<Match> findByUserIdAndJobIdIn(Long userId, List<String> jobIds);
    List<Match> findByJobId(String jobId);
    void markStaleByUserId(Long userId);
    void markStaleByJobId(String jobId);
    void deleteByJobId(String jobId);
    int countByUserId(Long userId);

    default Match getByIdOrThrow(String id) {
        return findById(id).orElseThrow(
                () -> new DomainException(ErrorCode.MATCH_NOT_FOUND));
    }
}

package com.careeros.domain.candidate.repository;

import com.careeros.domain.candidate.entity.CandidateGraph;

import java.util.List;
import java.util.Optional;

public interface CandidateGraphRepository {
    CandidateGraph save(CandidateGraph graph);
    Optional<CandidateGraph> findByUserId(Long userId);
    CandidateGraph getByUserIdOrThrow(Long userId);
    List<Long> findAllReadyUserIds();
}

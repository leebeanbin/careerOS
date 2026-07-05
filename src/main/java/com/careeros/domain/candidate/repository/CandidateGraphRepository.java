package com.careeros.domain.candidate.repository;

import com.careeros.domain.candidate.entity.CandidateGraph;
import com.careeros.domain.job.entity.RoleCategory;

import java.util.List;
import java.util.Optional;

public interface CandidateGraphRepository {
    CandidateGraph save(CandidateGraph graph);
    Optional<CandidateGraph> findByUserId(Long userId);
    CandidateGraph getByUserIdOrThrow(Long userId);
    List<Long> findAllReadyUserIds();

    /** Bounded, role-prefiltered scan for match discovery — never findAll()-then-cap in Java.
     *  Mirrors MatchCalculator.computeRoleScore's own roleFits lookup so discovery only
     *  surfaces candidates a real match would score above 0 on the role dimension.
     *  roleCategory == null means no filter (fallback for ambiguous/UNKNOWN classification). */
    List<Long> findReadyUserIdsForDiscovery(RoleCategory roleCategory, double minFitScore, int limit);
}

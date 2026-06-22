package com.careeros.domain.candidate.repository;

import com.careeros.domain.candidate.entity.CandidatePreference;

import java.util.Optional;

public interface CandidatePreferenceRepository {
    CandidatePreference save(CandidatePreference preference);
    Optional<CandidatePreference> findByUserId(Long userId);
}

package com.careeros.domain.candidate.service;

import com.careeros.domain.candidate.dto.CandidateDto;

public interface CandidateService {
    CandidateDto.GraphResponse getGraph(Long userId);
    CandidateDto.PreferenceResponse getPreferences(Long userId);
    CandidateDto.PreferenceResponse updatePreferences(Long userId, CandidateDto.PreferenceRequest request);
}

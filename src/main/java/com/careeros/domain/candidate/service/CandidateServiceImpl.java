package com.careeros.domain.candidate.service;

import com.careeros.domain.candidate.dto.CandidateDto;
import com.careeros.domain.candidate.entity.CandidateGraph;
import com.careeros.domain.candidate.entity.CandidatePreference;
import com.careeros.domain.candidate.repository.CandidateGraphRepository;
import com.careeros.domain.candidate.repository.CandidatePreferenceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class CandidateServiceImpl implements CandidateService {

    private final CandidateGraphRepository graphRepository;
    private final CandidatePreferenceRepository preferenceRepository;

    @Override
    @Transactional(readOnly = true)
    public CandidateDto.GraphResponse getGraph(Long userId) {
        CandidateGraph graph = graphRepository.findByUserId(userId)
                .orElseGet(() -> CandidateGraph.empty(userId));
        return CandidateDto.GraphResponse.from(graph);
    }

    @Override
    @Transactional(readOnly = true)
    public CandidateDto.PreferenceResponse getPreferences(Long userId) {
        CandidatePreference preference = preferenceRepository.findByUserId(userId)
                .orElseGet(() -> CandidatePreference.defaultPreference(userId));
        return CandidateDto.PreferenceResponse.from(preference);
    }

    @Override
    public CandidateDto.PreferenceResponse updatePreferences(Long userId, CandidateDto.PreferenceRequest request) {
        CandidatePreference preference = preferenceRepository.findByUserId(userId)
                .orElseGet(() -> CandidatePreference.defaultPreference(userId));

        preference.update(request.countries(), request.employmentTypes(),
                request.remoteTypes(), request.roleCategories());
        CandidatePreference saved = preferenceRepository.save(preference);

        return CandidateDto.PreferenceResponse.from(saved);
    }
}

package com.careeros.domain.candidate.service;

import com.careeros.domain.candidate.dto.CandidateDto;
import com.careeros.domain.candidate.entity.CandidateGraph;
import com.careeros.domain.candidate.entity.CandidatePreference;
import com.careeros.domain.candidate.repository.CandidateGraphRepository;
import com.careeros.domain.candidate.repository.CandidatePreferenceRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CandidateServiceTest {

    @Mock CandidateGraphRepository graphRepository;
    @Mock CandidatePreferenceRepository preferenceRepository;
    @InjectMocks CandidateServiceImpl candidateService;

    @Test
    void getGraph_found_returnsGraphResponse() {
        CandidateGraph graph = CandidateGraph.empty(1L);
        when(graphRepository.findByUserId(1L)).thenReturn(Optional.of(graph));

        CandidateDto.GraphResponse result = candidateService.getGraph(1L);

        assertThat(result).isNotNull();
        assertThat(result.skills()).isNotNull();
    }

    @Test
    void getGraph_notFound_returnsEmptyGraph() {
        when(graphRepository.findByUserId(1L)).thenReturn(Optional.empty());

        CandidateDto.GraphResponse result = candidateService.getGraph(1L);

        assertThat(result).isNotNull();
        assertThat(result.skills()).isEmpty();
    }

    @Test
    void getPreferences_found_returnsPreferenceResponse() {
        CandidatePreference pref = CandidatePreference.defaultPreference(1L);
        when(preferenceRepository.findByUserId(1L)).thenReturn(Optional.of(pref));

        CandidateDto.PreferenceResponse result = candidateService.getPreferences(1L);

        assertThat(result).isNotNull();
    }

    @Test
    void getPreferences_notFound_returnsDefault() {
        when(preferenceRepository.findByUserId(1L)).thenReturn(Optional.empty());

        CandidateDto.PreferenceResponse result = candidateService.getPreferences(1L);

        assertThat(result).isNotNull();
    }

    @Test
    void updatePreferences_existing_updatesAndSaves() {
        CandidatePreference existing = CandidatePreference.defaultPreference(1L);
        when(preferenceRepository.findByUserId(1L)).thenReturn(Optional.of(existing));
        when(preferenceRepository.save(any())).thenReturn(existing);

        CandidateDto.PreferenceRequest req = new CandidateDto.PreferenceRequest(
                List.of("KR"), List.of("FULL_TIME"), List.of("REMOTE"), List.of("BACKEND_ENGINEER"));

        candidateService.updatePreferences(1L, req);

        verify(preferenceRepository).save(existing);
    }

    @Test
    void updatePreferences_notFound_createsDefaultThenSaves() {
        when(preferenceRepository.findByUserId(1L)).thenReturn(Optional.empty());
        when(preferenceRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        CandidateDto.PreferenceRequest req = new CandidateDto.PreferenceRequest(
                List.of("US"), List.of(), List.of(), List.of());

        candidateService.updatePreferences(1L, req);

        verify(preferenceRepository).save(any(CandidatePreference.class));
    }
}

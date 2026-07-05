package com.careeros.domain.match.service;

import com.careeros.domain.candidate.entity.CandidateGraph;
import com.careeros.domain.candidate.entity.RoleFitProfile;
import com.careeros.domain.candidate.repository.CandidateGraphRepository;
import com.careeros.domain.job.entity.Job;
import com.careeros.domain.job.entity.RoleCategory;
import com.careeros.domain.job.repository.JobRepository;
import com.careeros.domain.match.entity.Match;
import com.careeros.domain.match.repository.MatchRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MatchDiscoveryServiceTest {

    @Mock CandidateGraphRepository candidateGraphRepository;
    @Mock JobRepository jobRepository;
    @Mock MatchRepository matchRepository;
    @Mock MatchRecalculationPublisher matchRecalculationPublisher;

    private MatchDiscoveryService service() {
        MatchDiscoveryService s = new MatchDiscoveryService(
                candidateGraphRepository, jobRepository, matchRepository, matchRecalculationPublisher);
        ReflectionTestUtils.setField(s, "discoveryEnabled", true);
        ReflectionTestUtils.setField(s, "maxJobsPerSweep", 200);
        ReflectionTestUtils.setField(s, "maxCandidatesPerSweep", 500);
        ReflectionTestUtils.setField(s, "roleFitThreshold", 0.3);
        return s;
    }

    private Job jobWithId(String id) {
        Job job = mock(Job.class);
        when(job.getId()).thenReturn(id);
        return job;
    }

    @Test
    void discoverForNewCandidate_roleFitAboveThreshold_enqueuesUnmatchedJobsOnly() {
        CandidateGraph graph = CandidateGraph.empty(1L);
        graph.applyAnalysis(List.of(), List.of(),
                List.of(RoleFitProfile.of("BACKEND_ENGINEER", 0.8)), "BACKEND_ENGINEER");
        when(candidateGraphRepository.findByUserId(1L)).thenReturn(java.util.Optional.of(graph));

        Job job1 = jobWithId("job-1");
        Job job2 = jobWithId("job-2");
        when(jobRepository.findActiveForDiscovery(eq(List.of(RoleCategory.BACKEND_ENGINEER)), eq(200)))
                .thenReturn(List.of(job1, job2));
        when(matchRepository.findByUserIdAndJobIdIn(1L, List.of("job-1", "job-2")))
                .thenReturn(List.of(Match.pending(1L, "job-1"))); // job-1 already matched

        service().discoverForNewCandidate(1L);

        verify(matchRecalculationPublisher).enqueue(1L, "job-2", "CANDIDATE_DISCOVERY");
        verify(matchRecalculationPublisher, never()).enqueue(eq(1L), eq("job-1"), anyString());
    }

    @Test
    void discoverForNewCandidate_belowThreshold_excludedFromCategoryFilter() {
        CandidateGraph graph = CandidateGraph.empty(1L);
        graph.applyAnalysis(List.of(), List.of(),
                List.of(RoleFitProfile.of("BACKEND_ENGINEER", 0.1)), "BACKEND_ENGINEER");
        when(candidateGraphRepository.findByUserId(1L)).thenReturn(java.util.Optional.of(graph));
        when(jobRepository.findActiveForDiscovery(eq(List.of()), eq(200))).thenReturn(List.of());

        service().discoverForNewCandidate(1L);

        // no category cleared the 0.3 threshold -> empty filter list (fallback to "no filter"), not skipped entirely
        verify(jobRepository).findActiveForDiscovery(eq(List.of()), eq(200));
    }

    @Test
    void discoverForNewCandidate_discoveryDisabled_doesNothing() {
        MatchDiscoveryService s = service();
        ReflectionTestUtils.setField(s, "discoveryEnabled", false);

        s.discoverForNewCandidate(1L);

        verifyNoInteractions(candidateGraphRepository, jobRepository, matchRecalculationPublisher);
    }

    @Test
    void discoverForNewJob_unknownRoleCategory_skipsDiscoveryEntirely() {
        Job job = mock(Job.class);
        when(job.isActive()).thenReturn(true);
        when(job.getRoleCategory()).thenReturn(RoleCategory.UNKNOWN);
        when(jobRepository.findById("job-1")).thenReturn(java.util.Optional.of(job));

        service().discoverForNewJob("job-1");

        // couldn't classify this posting -> don't spend a discovery sweep on it at all
        verifyNoInteractions(candidateGraphRepository, matchRecalculationPublisher);
        verify(matchRepository, never()).findByJobId(anyString());
    }

    @Test
    void discoverForNewJob_knownRoleCategory_discoversCandidates() {
        Job job = mock(Job.class);
        when(job.isActive()).thenReturn(true);
        when(job.getRoleCategory()).thenReturn(RoleCategory.BACKEND_ENGINEER);
        when(jobRepository.findById("job-1")).thenReturn(java.util.Optional.of(job));
        when(candidateGraphRepository.findReadyUserIdsForDiscovery(
                eq(RoleCategory.BACKEND_ENGINEER), eq(0.3), eq(500)))
                .thenReturn(List.of(5L));
        when(matchRepository.findByJobId("job-1")).thenReturn(List.of());

        service().discoverForNewJob("job-1");

        verify(matchRecalculationPublisher).enqueue(5L, "job-1", "JOB_DISCOVERY");
    }
}

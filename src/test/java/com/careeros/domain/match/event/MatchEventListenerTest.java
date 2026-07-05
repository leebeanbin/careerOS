package com.careeros.domain.match.event;

import com.careeros.domain.candidate.event.CandidateGraphUpdatedEvent;
import com.careeros.domain.job.event.JobNormalizedEvent;
import com.careeros.domain.match.repository.MatchRepository;
import com.careeros.domain.match.repository.RedisMatchCacheRepository;
import com.careeros.domain.match.service.MatchDiscoveryService;
import com.careeros.domain.match.service.MatchRecalculationPublisher;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.careeros.domain.match.entity.Match;
import java.util.List;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MatchEventListenerTest {

    @Mock MatchRepository matchRepository;
    @Mock RedisMatchCacheRepository matchCacheRepository;
    @Mock MatchRecalculationPublisher matchRecalculationPublisher;
    @Mock MatchDiscoveryService matchDiscoveryService;
    @InjectMocks MatchEventListener listener;

    @Test
    void onCandidateGraphUpdated_existingStaleMatches_enqueuesRecalculationNotDiscovery() {
        CandidateGraphUpdatedEvent event = new CandidateGraphUpdatedEvent(1L, "graph-1", 2);
        Match staleMatch = Match.pending(1L, "job-1");
        when(matchRepository.findByUserId(1L)).thenReturn(List.of(staleMatch));

        listener.onCandidateGraphUpdated(event);

        verify(matchRepository).markStaleByUserId(1L);
        verify(matchCacheRepository).invalidate(1L);
        verify(matchRecalculationPublisher).enqueue(eq(1L), eq("job-1"), anyString());
        verify(matchDiscoveryService, never()).discoverForNewCandidate(anyLong());
    }

    @Test
    void onCandidateGraphUpdated_noExistingMatches_triggersDiscoveryNotEnqueue() {
        CandidateGraphUpdatedEvent event = new CandidateGraphUpdatedEvent(1L, "graph-1", 2);
        when(matchRepository.findByUserId(1L)).thenReturn(List.of());

        listener.onCandidateGraphUpdated(event);

        verify(matchDiscoveryService).discoverForNewCandidate(1L);
        verify(matchRecalculationPublisher, never()).enqueue(anyLong(), anyString(), anyString());
    }

    @Test
    void onJobNormalized_noExistingMatches_triggersDiscovery() {
        JobNormalizedEvent event = new JobNormalizedEvent("job-1", "raw-1", "GREENHOUSE");
        when(matchRepository.findByJobId("job-1")).thenReturn(List.of());

        listener.onJobNormalized(event);

        verify(matchRepository).markStaleByJobId("job-1");
        verify(matchDiscoveryService).discoverForNewJob("job-1");
    }

    @Test
    void onJobNormalized_existingMatches_doesNotTriggerDiscovery() {
        JobNormalizedEvent event = new JobNormalizedEvent("job-1", "raw-1", "GREENHOUSE");
        when(matchRepository.findByJobId("job-1")).thenReturn(List.of(Match.pending(1L, "job-1")));

        listener.onJobNormalized(event);

        verify(matchRepository).markStaleByJobId("job-1");
        verify(matchDiscoveryService, never()).discoverForNewJob(anyString());
    }

    @Test
    void onMatchCalculated_invalidatesCache() {
        MatchCalculatedEvent event = new MatchCalculatedEvent("m-1", 1L, 80.0, 70.0);

        listener.onMatchCalculated(event);

        verify(matchCacheRepository).invalidate(1L);
    }
}

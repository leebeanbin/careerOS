package com.careeros.domain.match.event;

import com.careeros.domain.candidate.event.CandidateGraphUpdatedEvent;
import com.careeros.domain.job.event.JobNormalizedEvent;
import com.careeros.domain.match.repository.MatchRepository;
import com.careeros.domain.match.repository.RedisMatchCacheRepository;
import com.careeros.global.common.RedisQueueConsumer;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.careeros.domain.match.entity.Match;
import java.util.List;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MatchEventListenerTest {

    @Mock MatchRepository matchRepository;
    @Mock RedisMatchCacheRepository matchCacheRepository;
    @Mock RedisQueueConsumer redisQueueConsumer;
    @Spy ObjectMapper objectMapper;
    @InjectMocks MatchEventListener listener;

    void setUp() {
        ReflectionTestUtils.setField(listener, "matchQueueKey", "queue:match-recalculation");
    }

    @Test
    void onCandidateGraphUpdated_marksStaleAndInvalidatesCacheAndEnqueues() throws Exception {
        setUp();
        CandidateGraphUpdatedEvent event = new CandidateGraphUpdatedEvent(1L, "graph-1", 2);

        Match staleMatch = Match.pending(1L, "job-1");
        when(matchRepository.findByUserId(1L)).thenReturn(List.of(staleMatch));

        listener.onCandidateGraphUpdated(event);

        verify(matchRepository).markStaleByUserId(1L);
        verify(matchCacheRepository).invalidate(1L);
        verify(redisQueueConsumer).enqueue(eq("queue:match-recalculation"), anyString());
    }

    @Test
    void onJobNormalized_marksStaleByJobId() {
        JobNormalizedEvent event = new JobNormalizedEvent("job-1", "raw-1", "GREENHOUSE");

        listener.onJobNormalized(event);

        verify(matchRepository).markStaleByJobId("job-1");
    }

    @Test
    void onMatchCalculated_invalidatesCache() {
        MatchCalculatedEvent event = new MatchCalculatedEvent("m-1", 1L, 80.0, 70.0);

        listener.onMatchCalculated(event);

        verify(matchCacheRepository).invalidate(1L);
    }
}

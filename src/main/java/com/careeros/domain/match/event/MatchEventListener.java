package com.careeros.domain.match.event;

import com.careeros.domain.candidate.event.CandidateGraphUpdatedEvent;
import com.careeros.domain.job.event.JobNormalizedEvent;
import com.careeros.domain.match.entity.Match;
import com.careeros.domain.match.repository.MatchRepository;
import com.careeros.domain.match.repository.RedisMatchCacheRepository;
import com.careeros.global.common.RedisQueueConsumer;

import java.util.List;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@RequiredArgsConstructor
@Slf4j
public class MatchEventListener {

    private final MatchRepository matchRepository;
    private final RedisMatchCacheRepository matchCacheRepository;
    private final RedisQueueConsumer redisQueueConsumer;
    private final ObjectMapper objectMapper;

    @Value("${app.queue.match-recalculation}")
    private String matchQueueKey;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async("eventExecutor")
    public void onCandidateGraphUpdated(CandidateGraphUpdatedEvent event) {
        Long userId = event.userId();
        matchRepository.markStaleByUserId(userId);
        matchCacheRepository.invalidate(userId);
        List<Match> stale = matchRepository.findByUserId(userId);
        stale.forEach(m -> enqueueRecalculation(userId, m.getJobId(), "GRAPH_UPDATED"));
        log.debug("Matches marked stale and {} recalculation(s) queued for userId={}", stale.size(), userId);
    }

    // fallbackExecution: the publisher is a Mongo-only service with no active tx —
    // without it this AFTER_COMMIT listener is silently skipped (event lost)
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    @Async("eventExecutor")
    public void onJobNormalized(JobNormalizedEvent event) {
        String jobId = event.jobId();
        matchRepository.markStaleByJobId(jobId);
        log.debug("Matches marked stale for jobId={}", jobId);
    }

    /**
     * Invalidate the per-user top-match cache after a new match is computed.
     * This ensures the next GET /matches call fetches fresh results from MongoDB.
     */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async("eventExecutor")
    public void onMatchCalculated(MatchCalculatedEvent event) {
        matchCacheRepository.invalidate(event.userId());
        log.debug("Match cache invalidated after calculation: userId={} matchId={}",
                event.userId(), event.matchId());
    }

    private void enqueueRecalculation(Long userId, String jobId, String reason) {
        try {
            record RecalculationMessage(Long userId, String jobId, String reason) {
            }
            String payload = objectMapper.writeValueAsString(new RecalculationMessage(userId, jobId, reason));
            redisQueueConsumer.enqueue(matchQueueKey, payload);
        } catch (JsonProcessingException e) {
            log.error("Failed to enqueue match recalculation: userId={}", userId, e);
        }
    }
}

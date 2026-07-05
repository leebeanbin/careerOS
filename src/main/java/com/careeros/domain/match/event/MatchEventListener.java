package com.careeros.domain.match.event;

import com.careeros.domain.candidate.event.CandidateGraphUpdatedEvent;
import com.careeros.domain.job.event.JobNormalizedEvent;
import com.careeros.domain.match.entity.Match;
import com.careeros.domain.match.repository.MatchRepository;
import com.careeros.domain.match.repository.RedisMatchCacheRepository;
import com.careeros.domain.match.service.MatchDiscoveryService;
import com.careeros.domain.match.service.MatchRecalculationPublisher;

import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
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
    private final MatchRecalculationPublisher matchRecalculationPublisher;
    private final MatchDiscoveryService matchDiscoveryService;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async("eventExecutor")
    public void onCandidateGraphUpdated(CandidateGraphUpdatedEvent event) {
        Long userId = event.userId();
        matchRepository.markStaleByUserId(userId);
        matchCacheRepository.invalidate(userId);
        List<Match> stale = matchRepository.findByUserId(userId);
        if (stale.isEmpty()) {
            // first-time candidate (or one whose matches were all previously purged) —
            // nothing to mark stale, so discover new candidate x job pairs instead
            matchDiscoveryService.discoverForNewCandidate(userId);
        } else {
            stale.forEach(m -> matchRecalculationPublisher.enqueue(userId, m.getJobId(), "GRAPH_UPDATED"));
        }
        log.debug("Matches marked stale and {} recalculation(s) queued for userId={}", stale.size(), userId);
    }

    // fallbackExecution: the publisher is a Mongo-only service with no active tx —
    // without it this AFTER_COMMIT listener is silently skipped (event lost)
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    @Async("eventExecutor")
    public void onJobNormalized(JobNormalizedEvent event) {
        String jobId = event.jobId();
        matchRepository.markStaleByJobId(jobId);
        if (matchRepository.findByJobId(jobId).isEmpty()) {
            // brand-new job with zero matches yet — discover candidates instead of a no-op mark
            matchDiscoveryService.discoverForNewJob(jobId);
        }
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
}

package com.careeros.domain.match.service;

import com.careeros.domain.candidate.entity.CandidateGraph;
import com.careeros.domain.candidate.entity.GraphStatus;
import com.careeros.domain.candidate.entity.RoleFitProfile;
import com.careeros.domain.candidate.repository.CandidateGraphRepository;
import com.careeros.domain.job.entity.Job;
import com.careeros.domain.job.entity.RoleCategory;
import com.careeros.domain.job.repository.JobRepository;
import com.careeros.domain.match.entity.Match;
import com.careeros.domain.match.repository.MatchRepository;
import com.careeros.global.lock.DistributedLock;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Closes the "first match ever" gap: MatchEventListener only marked EXISTING matches
 * stale, so a brand-new candidate (zero matches) or a brand-new job (zero matches)
 * never got scored against anything. This service enumerates a bounded, role-prefiltered
 * candidate set and enqueues recalculation for pairs that don't have a Match yet — actual
 * scoring still goes through the existing queue:match-recalculation + MatchRecalculationWorker
 * + MatchServiceImpl.calculateMatch (already upsert-safe, unchanged).
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class MatchDiscoveryService {

    private final CandidateGraphRepository candidateGraphRepository;
    private final JobRepository jobRepository;
    private final MatchRepository matchRepository;
    private final MatchRecalculationPublisher matchRecalculationPublisher;

    @Value("${app.match.discovery.enabled:true}")
    private boolean discoveryEnabled;

    @Value("${app.match.discovery.max-jobs-per-sweep:200}")
    private int maxJobsPerSweep;

    @Value("${app.match.discovery.max-candidates-per-sweep:500}")
    private int maxCandidatesPerSweep;

    @Value("${app.match.discovery.role-fit-threshold:0.3}")
    private double roleFitThreshold;

    @DistributedLock(key = "'lock:match-discovery:candidate:' + #userId", leaseTime = 30000)
    public void discoverForNewCandidate(Long userId) {
        if (!discoveryEnabled) return;
        Optional<CandidateGraph> graphOpt = candidateGraphRepository.findByUserId(userId);
        if (graphOpt.isEmpty() || graphOpt.get().getStatus() != GraphStatus.READY) return;

        List<RoleCategory> categories = resolveRoleCategories(graphOpt.get());
        List<Job> candidates = jobRepository.findActiveForDiscovery(categories, maxJobsPerSweep);
        if (candidates.isEmpty()) return;

        List<String> jobIds = candidates.stream().map(Job::getId).toList();
        Set<String> alreadyMatched = matchRepository.findByUserIdAndJobIdIn(userId, jobIds).stream()
                .map(Match::getJobId)
                .collect(Collectors.toSet());

        int enqueued = 0;
        for (String jobId : jobIds) {
            if (alreadyMatched.contains(jobId)) continue;
            matchRecalculationPublisher.enqueue(userId, jobId, "CANDIDATE_DISCOVERY");
            enqueued++;
        }
        log.info("Match discovery for new candidate: userId={} scanned={} enqueued={}",
                userId, candidates.size(), enqueued);
    }

    @DistributedLock(key = "'lock:match-discovery:job:' + #jobId", leaseTime = 30000)
    public void discoverForNewJob(String jobId) {
        if (!discoveryEnabled) return;
        Optional<Job> jobOpt = jobRepository.findById(jobId);
        if (jobOpt.isEmpty() || !jobOpt.get().isActive()) return;

        RoleCategory roleCategory = jobOpt.get().getRoleCategory();
        if (roleCategory == RoleCategory.UNKNOWN) {
            // couldn't classify this posting (often a failed normalization AI call, not a
            // genuinely ambiguous title) — don't spend a discovery sweep finding candidates
            // for a job we have no basis to consider relevant to anyone. MatchServiceImpl
            // also hides any UNKNOWN-role match that slips in via another path, but skipping
            // discovery here avoids the wasted enqueue/scoring work entirely.
            log.debug("Skipping match discovery for jobId={} — roleCategory is UNKNOWN", jobId);
            return;
        }
        List<Long> candidateUserIds = candidateGraphRepository.findReadyUserIdsForDiscovery(
                roleCategory, roleFitThreshold, maxCandidatesPerSweep);
        if (candidateUserIds.isEmpty()) return;

        Set<Long> alreadyMatched = matchRepository.findByJobId(jobId).stream()
                .map(Match::getUserId)
                .collect(Collectors.toSet());

        int enqueued = 0;
        for (Long userId : candidateUserIds) {
            if (alreadyMatched.contains(userId)) continue;
            matchRecalculationPublisher.enqueue(userId, jobId, "JOB_DISCOVERY");
            enqueued++;
        }
        log.info("Match discovery for new job: jobId={} scanned={} enqueued={}",
                jobId, candidateUserIds.size(), enqueued);
    }

    /** UNKNOWN/no roleFits yet -> empty list means "no filter" at the repository layer,
     *  so an ambiguous candidate still gets discovered against the most recent jobs
     *  instead of being silently skipped. */
    private List<RoleCategory> resolveRoleCategories(CandidateGraph graph) {
        List<RoleFitProfile> roleFits = graph.getRoleFits();
        if (roleFits == null || roleFits.isEmpty()) return List.of();
        return roleFits.stream()
                .filter(r -> r.getFitScore() >= roleFitThreshold)
                .map(r -> parseRoleCategory(r.getRoleCategory()))
                .filter(rc -> rc != null && rc != RoleCategory.UNKNOWN)
                .distinct()
                .toList();
    }

    private RoleCategory parseRoleCategory(String name) {
        try {
            return RoleCategory.valueOf(name);
        } catch (Exception e) {
            return null;
        }
    }
}

package com.careeros.domain.match.service;

import com.careeros.domain.candidate.entity.CandidateGraph;
import com.careeros.domain.candidate.entity.CandidatePreference;
import com.careeros.domain.candidate.repository.CandidateGraphRepository;
import com.careeros.domain.candidate.repository.CandidatePreferenceRepository;
import com.careeros.domain.job.entity.Job;
import com.careeros.domain.job.entity.RoleCategory;
import com.careeros.domain.job.repository.JobRepository;
import com.careeros.domain.match.dto.MatchDto;
import com.careeros.domain.match.entity.Match;
import com.careeros.domain.match.entity.MatchExplanation;
import com.careeros.domain.match.entity.ScoreBreakdown;
import com.careeros.domain.match.event.MatchCalculatedEvent;
import com.careeros.domain.match.event.StrongMatchFoundEvent;
import com.careeros.domain.match.repository.MatchRepository;
import com.careeros.domain.match.repository.RedisMatchCacheRepository;
import com.careeros.global.lock.DistributedLock;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class MatchServiceImpl implements MatchService {

    private final MatchRepository matchRepository;
    private final RedisMatchCacheRepository matchCacheRepository;
    private final CandidateGraphRepository candidateGraphRepository;
    private final CandidatePreferenceRepository candidatePreferenceRepository;
    private final JobRepository jobRepository;
    private final MatchCalculator matchCalculator;
    private final MatchExplanationBuilder explanationBuilder;
    private final ApplicationEventPublisher eventPublisher;
    private final MeterRegistry meterRegistry;

    @Override
    @Transactional(readOnly = true)
    public List<MatchDto.ListItem> listMatches(Long userId) {
        // TODO [P3]: cache stampede — concurrent misses all hit MongoDB simultaneously.
        //  Fix: short-circuit with Redis SETNX lock per userId before the orElseGet.
        return matchCacheRepository.findTop(userId).orElseGet(() -> {
            List<Match> matches = matchRepository.findVisibleByUserId(userId);
            Map<String, Job> jobById = loadJobMap(matches.stream().map(Match::getJobId).toList());
            List<MatchDto.ListItem> items = matches.stream()
                    .map(m -> toListItem(m, jobById.get(m.getJobId())))
                    .toList();
            matchCacheRepository.putTop(userId, items);
            return items;
        });
    }

    @Override
    @Transactional(readOnly = true)
    public MatchDto.DetailResponse getMatch(String matchId, Long userId) {
        Match match = matchRepository.getByIdOrThrow(matchId);
        match.assertOwnership(userId);
        Job job = jobRepository.findById(match.getJobId()).orElse(null);
        return toDetailResponse(match, job);
    }

    // leaseTime 10s is ample: calculate() is pure computation (no AI call — the
    // narrative is generated separately via the harness). Lock is the outer
    // interceptor via DistributedLockAspect @Order(0).
    @Override
    @Transactional
    @DistributedLock(key = "'lock:match:' + #userId + ':' + #jobId", leaseTime = 10000)
    public void calculateMatch(Long userId, String jobId) {
        CandidateGraph graph = candidateGraphRepository.findByUserId(userId)
                .orElse(null);
        if (graph == null) {
            log.warn("No candidate graph found for userId={}, skipping match calculation", userId);
            return;
        }

        Job job = jobRepository.findById(jobId).orElse(null);
        if (job == null || !job.isActive()) {
            log.warn("Job {} not found or not active, skipping match calculation", jobId);
            return;
        }

        CandidatePreference preference = candidatePreferenceRepository.findByUserId(userId)
                .orElse(CandidatePreference.defaultPreference(userId));

        Match match = matchRepository.findByUserIdAndJobId(userId, jobId)
                .orElse(Match.pending(userId, jobId));

        double previousScore = match.getScore();

        try {
            ScoreBreakdown breakdown = matchCalculator.calculate(graph, job, preference);
            MatchExplanation explanation = explanationBuilder.build(graph, job, preference, breakdown);
            match.applyScore(breakdown, explanation, graph.getVersion());
            if (job.getRoleCategory() == RoleCategory.UNKNOWN) {
                // job normalization couldn't classify this posting (often a failed AI call,
                // not necessarily a genuinely ambiguous title) — the scoring formula's neutral
                // defaults for 3 of 5 dimensions let it land in a plausible-looking mid-range
                // score regardless of real relevance. Single choke-point: whatever enqueued
                // this (discovery, stale recalculation, any future path), never surface it.
                match.hide();
            }
            matchRepository.save(match);

            eventPublisher.publishEvent(new MatchCalculatedEvent(match.getId(), userId, breakdown.getTotal(), previousScore));

            if (match.isStrongMatch()) {
                eventPublisher.publishEvent(new StrongMatchFoundEvent(userId, match.getId(), breakdown.getTotal()));
            }

            log.debug("Match calculated: userId={} jobId={} score={}", userId, jobId, breakdown.getTotal());
            meterRegistry.counter("careeros.match.calculation.total", "status", "success").increment();
        } catch (Exception e) {
            log.error("Match calculation failed: userId={} jobId={}", userId, jobId, e);
            match.markFailed();
            matchRepository.save(match);
            meterRegistry.counter("careeros.match.calculation.total", "status", "failure").increment();
        }
    }

    @Override
    @Transactional
    public void hideMatch(String matchId, Long userId) {
        Match match = matchRepository.getByIdOrThrow(matchId);
        match.assertOwnership(userId);
        match.hide();
        matchRepository.save(match);
        matchCacheRepository.invalidate(userId);
    }

    private Map<String, Job> loadJobMap(List<String> jobIds) {
        if (jobIds.isEmpty()) return Map.of();
        return jobRepository.findByIds(jobIds).stream()
                .collect(Collectors.toMap(Job::getId, j -> j));
    }

    private MatchDto.ListItem toListItem(Match match, Job job) {
        return new MatchDto.ListItem(
                match.getId(),
                match.getJobId(),
                job != null ? job.getTitle() : null,
                job != null ? job.getCompanyName() : null,
                match.getScore(),
                match.getStatus(),
                match.isStale(),
                match.getCalculatedAt()
        );
    }

    private MatchDto.DetailResponse toDetailResponse(Match match, Job job) {
        MatchDto.ScoreBreakdownDto breakdownDto = match.getScoreBreakdown() == null ? null :
                new MatchDto.ScoreBreakdownDto(
                        match.getScoreBreakdown().getSkillScore(),
                        match.getScoreBreakdown().getEvidenceScore(),
                        match.getScoreBreakdown().getRoleScore(),
                        match.getScoreBreakdown().getPreferenceScore(),
                        match.getScoreBreakdown().getFreshnessScore(),
                        match.getScoreBreakdown().getTotal()
                );

        MatchDto.ExplanationDto explanationDto = match.getExplanation() == null ? null :
                new MatchDto.ExplanationDto(
                        match.getExplanation().getSummary(),
                        match.getExplanation().getMatchedSkills(),
                        match.getExplanation().getMissingSkills(),
                        match.getExplanation().getPreferenceMismatches(),
                        match.getExplanation().getGeneratedBy()
                );

        return new MatchDto.DetailResponse(
                match.getId(),
                match.getJobId(),
                job != null ? job.getTitle() : null,
                job != null ? job.getCompanyName() : null,
                match.getScore(),
                match.getStatus(),
                match.isStale(),
                breakdownDto,
                explanationDto,
                match.getCalculatedAt()
        );
    }
}

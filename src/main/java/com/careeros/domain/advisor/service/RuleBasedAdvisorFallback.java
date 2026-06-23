package com.careeros.domain.advisor.service;

import com.careeros.domain.advisor.entity.*;
import com.careeros.domain.candidate.entity.CandidateGraph;
import com.careeros.domain.job.entity.Job;
import com.careeros.domain.match.entity.Match;
import com.careeros.domain.match.repository.MatchRepository;
import com.careeros.domain.job.repository.JobRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class RuleBasedAdvisorFallback {

    private final MatchRepository matchRepository;
    private final JobRepository jobRepository;
    private final SkillGapAnalyzer skillGapAnalyzer;

    public void populate(AdvisorReport report, CandidateGraph graph, Long userId) {
        List<Match> allMatches = matchRepository.findByUserId(userId);
        List<Match> topMatches = allMatches.stream()
                .filter(m -> !m.isStale())
                .limit(5)
                .toList();

        List<SkillGap> gaps = skillGapAnalyzer.analyze(graph, allMatches);
        List<SkillGap> topGaps = skillGapAnalyzer.topPriority(gaps, 5);

        List<RecommendedJob> recommended = buildRecommendedJobs(topMatches);
        List<RecommendedJob> applyNow = recommended.stream()
                .filter(r -> r.getApplyUrl() != null && !r.getApplyUrl().isBlank())
                .filter(r -> r.getScore() > 70)
                .toList();

        List<NextAction> actions = topGaps.stream()
                .limit(3)
                .map(g -> NextAction.skillGap(g.getSkillName(),
                        g.getSkillName() + " 역량 향상이 추천됩니다."))
                .toList();

        String headline = graph.getPrimaryRoleCategory() != null
                ? graph.getPrimaryRoleCategory() + " 커리어 요약"
                : "커리어 요약";

        report.complete(
                headline,
                "Based on your profile, here are your next recommended actions.",
                recommended, applyNow, topGaps, actions,
                ReportType.RULE_BASED
        );
    }

    private List<RecommendedJob> buildRecommendedJobs(List<Match> matches) {
        List<String> jobIds = matches.stream().map(Match::getJobId).toList();
        Map<String, Job> jobMap = jobRepository.findByIds(jobIds).stream()
                .collect(Collectors.toMap(Job::getId, j -> j));
        return matches.stream()
                .map(m -> {
                    Job j = jobMap.get(m.getJobId());
                    return j == null ? null : RecommendedJob.of(
                            j.getId(), j.getTitle(), j.getCompanyName(),
                            m.getScore(), j.getApplyUrl(), null);
                })
                .filter(r -> r != null)
                .toList();
    }
}

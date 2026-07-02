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
                .map(g -> NextAction.skillGap(g.getSkillName(), actionMessage(g)))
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

    private String actionMessage(SkillGap gap) {
        String name = gap.getSkillName();
        return switch (gap.getGapTypeOrDefault()) {
            case MARKET_GAP -> name + "은(는) 다수 공고의 핵심 요구사항입니다. 우선 학습을 추천합니다.";
            case SKILL_GAP -> name + " 학습이 추천됩니다.";
            case EVIDENCE_GAP -> name + " 사용 프로젝트를 GitHub에 공개해 증거를 보강하세요.";
            case DEPTH_GAP -> name + "을(를) 실제로 구현하는 프로젝트로 깊이를 증명하세요.";
            case ROLE_FIT_GAP -> "목표 직무에 맞게 " + name + " 중심으로 포트폴리오 서사를 재구성하세요.";
            case EXECUTION_GAP -> "테스트 코드와 실행 방법 문서를 추가해 검증 가능성을 높이세요.";
            case DOCUMENTATION_GAP -> "API 문서(OpenAPI/Swagger)와 아키텍처 문서를 추가하세요.";
        };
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

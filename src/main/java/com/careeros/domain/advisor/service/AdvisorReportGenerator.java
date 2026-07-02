package com.careeros.domain.advisor.service;

import com.careeros.domain.advisor.entity.*;
import com.careeros.domain.candidate.entity.CandidateGraph;
import com.careeros.domain.candidate.entity.CandidateSkill;
import com.careeros.domain.github.entity.GithubRepositoryAnalysis;
import com.careeros.domain.github.repository.GithubRepositoryAnalysisRepository;
import com.careeros.domain.resume.entity.ResumeAnalysisResult;
import com.careeros.domain.job.entity.Job;
import com.careeros.domain.job.repository.JobRepository;
import com.careeros.domain.match.entity.Match;
import com.careeros.domain.match.repository.MatchRepository;
import com.careeros.global.ai.AdvisorReportPayload;
import com.careeros.global.ai.AiCallException;
import com.careeros.global.ai.AiStructuredExtractor;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class AdvisorReportGenerator {

    private final AiStructuredExtractor aiExtractor;
    private final MatchRepository matchRepository;
    private final JobRepository jobRepository;
    private final GithubRepositoryAnalysisRepository githubAnalysisRepository;
    private final ObjectMapper objectMapper;

    public boolean tryGenerate(AdvisorReport report, CandidateGraph graph, Long userId,
                               ResumeAnalysisResult analysisResult) {
        try {
            String profileJson = buildCandidateProfileJson(graph, analysisResult, userId);
            String jobsJson = buildTopJobsJson(userId);
            AdvisorReportPayload payload = aiExtractor.generateAdvisorReport(profileJson, jobsJson);

            List<RecommendedJob> recommended = payload.recommendedJobs() == null ? List.of() :
                    payload.recommendedJobs().stream()
                            .map(j -> RecommendedJob.of(j.jobId(), j.title(), j.companyName(),
                                    j.score(), j.applyUrl(), j.narrative()))
                            .toList();

            List<RecommendedJob> applyNow = recommended.stream()
                    .filter(r -> r.getApplyUrl() != null && !r.getApplyUrl().isBlank())
                    .filter(r -> r.getScore() > 70)
                    .toList();

            List<SkillGap> gaps = payload.missingSkills() == null ? List.of() :
                    payload.missingSkills().stream()
                            .map(g -> SkillGap.of(g.skillName(), g.priority(), g.reason(), parseGapType(g.gapType())))
                            .toList();

            List<NextAction> actions = payload.nextActions() == null ? List.of() :
                    payload.nextActions().stream()
                            .map(a -> NextAction.of(a.priority(), a.type(), a.description(), a.skillName()))
                            .toList();

            report.complete(payload.headline(), payload.summary(),
                    recommended, applyNow, gaps, actions, ReportType.AI);
            report.applyGeneration(mapResumeSuggestions(payload), mapRoadmap(payload));
            return true;
        } catch (AiCallException e) {
            log.warn("AI advisor report call failed: {}", e.getMessage());
            return false;
        }
    }

    private String buildCandidateProfileJson(CandidateGraph graph, ResumeAnalysisResult analysisResult, Long userId) {
        try {
            record SkillContext(String name, String strength, int evidenceScore) {}
            record WorkCtx(String company, String title, String description) {}
            record ProfileSummary(String primaryRole, List<SkillContext> skills,
                                  List<WorkCtx> experiences, Map<String, Double> repoQuality, int version) {}
            List<SkillContext> skillContexts = graph.getSkills() == null ? List.of() :
                    graph.getSkills().stream()
                            .map(s -> new SkillContext(s.getSkillName(), s.getStrength().name(), s.getEvidenceScore()))
                            .toList();
            List<WorkCtx> experiences = analysisResult == null || analysisResult.getWorkExperiences() == null ? List.of() :
                    analysisResult.getWorkExperiences().stream()
                            .limit(3)
                            .map(w -> {
                                String desc = w.description() != null && w.description().length() > 100
                                        ? w.description().substring(0, 100) : w.description();
                                return new WorkCtx(w.companyName(), w.title(), desc);
                            })
                            .toList();
            return objectMapper.writeValueAsString(new ProfileSummary(
                    graph.getPrimaryRoleCategory(), skillContexts, experiences,
                    averageRubricByCategory(userId), graph.getVersion()));
        } catch (JsonProcessingException e) {
            return "{\"primaryRole\":\"UNKNOWN\",\"skills\":[],\"experiences\":[]}";
        }
    }

    /** Average LLM-judge rubric scores per category across the user's analyzed repos. */
    private Map<String, Double> averageRubricByCategory(Long userId) {
        return githubAnalysisRepository.findAllByUserId(userId).stream()
                .filter(a -> a.getRubricScores() != null)
                .flatMap(a -> a.getRubricScores().stream())
                .collect(Collectors.groupingBy(
                        GithubRepositoryAnalysis.RubricScore::category,
                        Collectors.averagingInt(GithubRepositoryAnalysis.RubricScore::score)));
    }

    private List<AdvisorReport.ResumeSuggestion> mapResumeSuggestions(AdvisorReportPayload payload) {
        if (payload.resumeSuggestions() == null) return List.of();
        return payload.resumeSuggestions().stream()
                .map(s -> new AdvisorReport.ResumeSuggestion(s.section(), s.current(), s.improved(), s.reason()))
                .toList();
    }

    private List<AdvisorReport.RoadmapWeek> mapRoadmap(AdvisorReportPayload payload) {
        if (payload.learningRoadmap() == null) return List.of();
        return payload.learningRoadmap().stream()
                .map(w -> new AdvisorReport.RoadmapWeek(w.week(), w.focus(),
                        w.actions() != null ? w.actions() : List.of()))
                .toList();
    }

    private GapType parseGapType(String raw) {
        if (raw == null) return GapType.SKILL_GAP;
        try { return GapType.valueOf(raw); } catch (IllegalArgumentException e) { return GapType.SKILL_GAP; }
    }

    private String buildTopJobsJson(Long userId) {
        try {
            List<Match> topMatches = matchRepository.findByUserId(userId).stream()
                    .filter(m -> !m.isStale())
                    .limit(5)
                    .toList();

            List<String> jobIds = topMatches.stream().map(Match::getJobId).toList();
            Map<String, Job> jobMap = jobRepository.findByIds(jobIds).stream()
                    .collect(Collectors.toMap(Job::getId, j -> j));

            record JobItem(String jobId, String title, String company, double score,
                           String applyUrl, List<String> missingSkills) {}
            List<JobItem> jobItems = topMatches.stream()
                    .map(m -> {
                        Job j = jobMap.get(m.getJobId());
                        if (j == null) return null;
                        List<String> missing = m.getExplanation() != null
                                ? m.getExplanation().getMissingSkills() : List.of();
                        return new JobItem(j.getId(), j.getTitle(), j.getCompanyName(),
                                m.getScore(), j.getApplyUrl(), missing);
                    })
                    .filter(item -> item != null)
                    .toList();

            return objectMapper.writeValueAsString(jobItems);
        } catch (JsonProcessingException e) {
            return "[]";
        }
    }
}

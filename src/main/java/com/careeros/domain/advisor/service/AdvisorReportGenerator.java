package com.careeros.domain.advisor.service;

import com.careeros.domain.advisor.entity.*;
import com.careeros.domain.advisor.repository.GapRankerSampleRepository;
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
import com.careeros.global.common.EnumUtils;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Slf4j
@Component
@RequiredArgsConstructor
public class AdvisorReportGenerator {

    private final AiStructuredExtractor aiExtractor;
    private final MatchRepository matchRepository;
    private final JobRepository jobRepository;
    private final GithubRepositoryAnalysisRepository githubAnalysisRepository;
    private final GapRankerSampleRepository gapRankerSampleRepository;
    private final SkillGapAnalyzer skillGapAnalyzer;
    private final AdvisorFewShotMemoryService fewShotMemoryService;
    private final ObjectMapper objectMapper;

    // Safety net beyond hidden-match filtering: catches any low-relevance match (UNKNOWN-role
    // jobs are already hidden at the source in MatchServiceImpl, but a genuinely poor skill/
    // evidence fit that scores below this shouldn't be presented as a "recommendation" either.
    @Value("${app.advisor.min-match-score:60}")
    private double minMatchScore;

    public boolean tryGenerate(AdvisorReport report, CandidateGraph graph, Long userId,
                               ResumeAnalysisResult analysisResult) {
        try {
            List<Match> topMatches = matchRepository.findVisibleByUserId(userId).stream()
                    .filter(m -> !m.isStale())
                    .filter(m -> m.getScore() >= minMatchScore)
                    .limit(5)
                    .toList();
            String profileJson = buildCandidateProfileJson(graph, analysisResult, userId);
            String jobsJson = buildTopJobsJson(topMatches);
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
                            .map(g -> {
                                GapType gapType = parseGapType(g.gapType());
                                return SkillGap.of(sanitizeSkillName(g.skillName(), gapType), g.priority(), g.reason(), gapType);
                            })
                            .toList();

            List<NextAction> actions = payload.nextActions() == null ? List.of() :
                    payload.nextActions().stream()
                            .map(a -> NextAction.of(a.priority(), a.type(), a.description(), a.skillName()))
                            .toList();

            report.complete(payload.headline(), payload.summary(),
                    recommended, applyNow, gaps, actions, ReportType.AI);
            report.applyGeneration(mapResumeSuggestions(payload, analysisResult), mapRoadmap(payload));
            Map<String, GapType> ruleGaps = ruleGapsBySkill(graph, topMatches);
            logGapAgreement(userId, gaps, ruleGaps);
            collectGapRankerSample(userId, report.getId(), profileJson, jobsJson,
                    graph.getPrimaryRoleCategory(), gaps, ruleGaps);
            fewShotMemoryService.recordConfirmedExamples(graph.getPrimaryRoleCategory(),
                    graph.getSkills() == null ? List.of() : graph.getSkills(), gaps, ruleGaps);
            return true;
        } catch (AiCallException e) {
            log.warn("AI advisor report call failed: {}", e.getMessage());
            return false;
        }
    }

    /** Deterministic classification for the same inputs — the eval baseline for LLM labels. */
    private Map<String, GapType> ruleGapsBySkill(CandidateGraph graph, List<Match> topMatches) {
        try {
            return skillGapAnalyzer.analyze(graph, topMatches).stream()
                    .collect(Collectors.toMap(
                            g -> g.getSkillName().toLowerCase(),
                            SkillGap::getGapTypeOrDefault,
                            (a, b) -> a));
        } catch (Exception e) {
            log.warn("Rule gap baseline failed (report unaffected): {}", e.getMessage());
            return Map.of();
        }
    }

    /** LLM-vs-rule gapType agreement — the measurable signal for prompt/model tuning. */
    private void logGapAgreement(Long userId, List<SkillGap> llmGaps, Map<String, GapType> ruleGaps) {
        int comparable = 0;
        int agreed = 0;
        for (SkillGap llmGap : llmGaps) {
            GapType rule = ruleGaps.get(llmGap.getSkillName().toLowerCase());
            if (rule == null) continue;
            comparable++;
            if (rule == llmGap.getGapTypeOrDefault()) agreed++;
        }
        if (comparable > 0) {
            log.info("GapType agreement: userId={} agreed={}/{} llmOnly={} ruleOnly={}",
                    userId, agreed, comparable, llmGaps.size() - comparable,
                    ruleGaps.size() - comparable);
        }
    }

    /** GapRanker training data (design doc v2) — accumulation must never break report generation. */
    private void collectGapRankerSample(Long userId, String reportId, String profileJson,
                                        String jobsJson, String primaryRole, List<SkillGap> gaps,
                                        Map<String, GapType> ruleGaps) {
        try {
            List<GapRankerSample.GapLabel> labels = gaps.stream()
                    .map(g -> {
                        GapType rule = ruleGaps.get(g.getSkillName().toLowerCase());
                        return new GapRankerSample.GapLabel(
                                g.getSkillName(), g.getGapTypeOrDefault().name(), g.getPriority(),
                                rule != null ? rule.name() : null);
                    })
                    .toList();
            gapRankerSampleRepository.save(
                    GapRankerSample.of(userId, reportId, profileJson, jobsJson, primaryRole, labels));
        } catch (Exception e) {
            log.warn("GapRanker sample collection failed (report unaffected): {}", e.getMessage());
        }
    }

    private String buildCandidateProfileJson(CandidateGraph graph, ResumeAnalysisResult analysisResult, Long userId) {
        try {
            record SkillContext(String name, String strength, int evidenceScore) {}
            record WorkCtx(String company, String title, String description) {}
            record ProfileSummary(String primaryRole, List<SkillContext> skills,
                                  List<WorkCtx> experiences, Map<String, Double> repoQuality, int version,
                                  List<AdvisorFewShotBranch.Example> referenceClassifications) {}
            // strongest-evidence skills first, capped — a 100+ skill graph would bloat
            // the prompt with weak WEAK-tier noise the LLM shouldn't weigh anyway
            List<SkillContext> skillContexts = graph.getSkills() == null ? List.of() :
                    graph.getSkills().stream()
                            .sorted(java.util.Comparator
                                    .comparingInt(CandidateSkill::getEvidenceScore).reversed()
                                    .thenComparing(java.util.Comparator.comparingDouble(CandidateSkill::getConfidence).reversed()))
                            .limit(40)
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
                    averageRubricByCategory(userId), graph.getVersion(),
                    fewShotMemoryService.fetchExamplesForRole(graph.getPrimaryRoleCategory())));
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

    private static final Pattern NUMBER_TOKEN = Pattern.compile("\\d+(?:[.,]\\d+)?");

    private List<AdvisorReport.ResumeSuggestion> mapResumeSuggestions(AdvisorReportPayload payload,
                                                                       ResumeAnalysisResult analysisResult) {
        if (payload.resumeSuggestions() == null) return List.of();
        String sourceText = buildSourceText(analysisResult);
        return payload.resumeSuggestions().stream()
                .filter(s -> {
                    boolean grounded = !containsInventedNumbers(s, sourceText);
                    if (!grounded) {
                        log.warn("Hallucination check dropped resume suggestion with invented numbers: {}",
                                s.improved());
                    }
                    return grounded;
                })
                .map(s -> new AdvisorReport.ResumeSuggestion(s.section(), s.current(), s.improved(), s.reason()))
                .toList();
    }

    /** Hallucination check (design doc Evaluation layer): every number in the improved
     *  sentence must exist in the candidate's own text — an LLM inventing "40% 개선"
     *  the resume never claimed would put a false claim in the user's resume. */
    private boolean containsInventedNumbers(AdvisorReportPayload.ResumeSuggestionItem s, String sourceText) {
        if (s.improved() == null) return false;
        Matcher m = NUMBER_TOKEN.matcher(s.improved());
        while (m.find()) {
            String number = m.group();
            boolean inCurrent = s.current() != null && s.current().contains(number);
            if (!inCurrent && !sourceText.contains(number)) return true;
        }
        return false;
    }

    private String buildSourceText(ResumeAnalysisResult analysisResult) {
        if (analysisResult == null) return "";
        StringBuilder sb = new StringBuilder();
        if (analysisResult.getBasics() != null && analysisResult.getBasics().summary() != null) {
            sb.append(analysisResult.getBasics().summary()).append(" ");
        }
        if (analysisResult.getWorkExperiences() != null) {
            analysisResult.getWorkExperiences().forEach(w -> {
                if (w.description() != null) sb.append(w.description()).append(" ");
            });
        }
        if (analysisResult.getProjects() != null) {
            analysisResult.getProjects().forEach(p -> {
                if (p.description() != null) sb.append(p.description()).append(" ");
            });
        }
        return sb.toString();
    }

    private List<AdvisorReport.RoadmapWeek> mapRoadmap(AdvisorReportPayload payload) {
        if (payload.learningRoadmap() == null) return List.of();
        return payload.learningRoadmap().stream()
                .map(w -> new AdvisorReport.RoadmapWeek(w.week(), w.focus(),
                        w.actions() != null ? w.actions() : List.of()))
                .toList();
    }

    private GapType parseGapType(String raw) {
        return EnumUtils.parse(GapType.class, raw, GapType.SKILL_GAP);
    }

    // Fallback display names for gapTypes that aren't tied to one specific skill —
    // mirrors the existing rule-based convention (TestCodeAnalyzer.TESTING_SKILL,
    // StructureAnalyzer.API_DOC_SKILL) rather than inventing a new one.
    private static final Map<GapType, String> STRUCTURAL_GAP_DISPLAY_NAMES = Map.of(
            GapType.ROLE_FIT_GAP, "Role Fit",
            GapType.EXECUTION_GAP, "Testing",
            GapType.DOCUMENTATION_GAP, "Documentation"
    );

    /** Defensive backstop for prompt drift: a small local model occasionally echoes the
     *  gapType itself as skillName (confirmed live for ROLE_FIT_GAP, which has no natural
     *  skill to name). Prompt guidance is the primary fix; this catches whatever slips through. */
    private String sanitizeSkillName(String skillName, GapType gapType) {
        if (skillName == null || skillName.isBlank() || skillName.equalsIgnoreCase(gapType.name())) {
            return STRUCTURAL_GAP_DISPLAY_NAMES.getOrDefault(gapType, skillName);
        }
        return skillName;
    }

    private String buildTopJobsJson(List<Match> topMatches) {
        try {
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

package com.careeros.domain.advisor.service;

import com.careeros.domain.advisor.dto.AdvisorDto;
import com.careeros.domain.advisor.entity.*;
import com.careeros.domain.advisor.event.AdvisorReportGeneratedEvent;
import com.careeros.domain.advisor.repository.AdvisorReportRepository;
import com.careeros.domain.advisor.repository.RedisAdvisorCacheRepository;
import com.careeros.domain.candidate.entity.CandidateGraph;
import com.careeros.domain.candidate.entity.CandidateSkill;
import com.careeros.domain.candidate.repository.CandidateGraphRepository;
import com.careeros.domain.job.entity.Job;
import com.careeros.domain.job.repository.JobRepository;
import com.careeros.domain.match.entity.Match;
import com.careeros.domain.match.repository.MatchRepository;
import com.careeros.global.ai.AdvisorReportPayload;
import com.careeros.global.ai.AiCallException;
import com.careeros.global.ai.AiStructuredExtractor;
import com.careeros.global.common.RedisQueueConsumer;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class AdvisorServiceImpl implements AdvisorService {

    private final AdvisorReportRepository reportRepository;
    private final RedisAdvisorCacheRepository advisorCacheRepository;
    private final CandidateGraphRepository graphRepository;
    private final MatchRepository matchRepository;
    private final JobRepository jobRepository;
    private final AiStructuredExtractor aiExtractor;
    private final RuleBasedAdvisorFallback fallback;
    private final ApplicationEventPublisher eventPublisher;
    private final RedisQueueConsumer redisQueueConsumer;
    private final ObjectMapper objectMapper;

    @Value("${app.queue.advisor-report}")
    private String advisorQueueKey;

    @Override
    public AdvisorDto.TriggerResponse triggerReport(Long userId, String reason) {
        AdvisorReport report = reportRepository.save(
                AdvisorReport.generating(userId, reason != null ? reason : "MANUAL"));
        enqueueReport(report.getId(), userId, reason);
        return new AdvisorDto.TriggerResponse(report.getId(), report.getStatus().name());
    }

    @Override
    public AdvisorDto.DashboardResponse getDashboard(Long userId) {
        return advisorCacheRepository.find(userId).orElseGet(() -> {
            AdvisorReport report = reportRepository.findLatestByUserId(userId).orElse(null);
            if (report == null) return null;
            AdvisorDto.DashboardResponse response = toResponse(report);
            advisorCacheRepository.put(userId, response);
            return response;
        });
    }

    @Override
    public AdvisorDto.ReportListResponse listReports(Long userId, int page, int size) {
        int clampedSize = Math.min(size, 50);
        List<AdvisorReport> reports = reportRepository.findByUserIdPaged(userId, page, clampedSize);
        long total = reportRepository.countByUserId(userId);
        List<AdvisorDto.ReportSummary> summaries = reports.stream()
                .map(r -> new AdvisorDto.ReportSummary(
                        r.getId(), r.getReportType(), r.getCreatedAt(), r.getStatus() != ReportStatus.READY))
                .toList();
        return new AdvisorDto.ReportListResponse(summaries, page, clampedSize, total);
    }

    @Override
    public AdvisorDto.ReportDetailResponse getReport(Long userId, String reportId) {
        AdvisorReport report = reportRepository.getByIdOrThrow(reportId);
        report.assertOwnership(userId);
        return toDetailResponse(report);
    }

    @Override
    public void generateReport(String reportId, Long userId, String reason) {
        AdvisorReport report = reportRepository.getByIdOrThrow(reportId);
        CandidateGraph graph = graphRepository.findByUserId(userId).orElse(null);

        if (graph == null) {
            report.fail();
            reportRepository.save(report);
            log.warn("Advisor report failed — no graph: userId={}", userId);
            return;
        }

        try {
            boolean aiSucceeded = tryAiReport(report, graph, userId);
            if (!aiSucceeded) {
                log.info("AI advisor failed, using rule-based fallback: reportId={}", reportId);
                fallback.populate(report, graph, userId);
            }
            reportRepository.save(report);
            int applyNowCount = report.getApplyNowList() != null ? report.getApplyNowList().size() : 0;
            eventPublisher.publishEvent(
                    new AdvisorReportGeneratedEvent(userId, reportId, report.getReportType(), reason, applyNowCount));
            advisorCacheRepository.invalidate(userId);
        } catch (Exception e) {
            log.error("Advisor report generation failed: reportId={}", reportId, e);
            report.fail();
            reportRepository.save(report);
        }
    }

    private boolean tryAiReport(AdvisorReport report, CandidateGraph graph, Long userId) {
        try {
            String profileJson = buildCandidateProfileJson(graph);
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
                            .map(g -> SkillGap.of(g.skillName(), g.priority(), g.reason()))
                            .toList();

            List<NextAction> actions = payload.nextActions() == null ? List.of() :
                    payload.nextActions().stream()
                            .map(a -> NextAction.of(a.priority(), a.type(), a.description(), a.skillName()))
                            .toList();

            report.complete(payload.headline(), payload.summary(),
                    recommended, applyNow, gaps, actions, ReportType.AI);
            return true;
        } catch (AiCallException e) {
            log.warn("AI advisor report call failed: {}", e.getMessage());
            return false;
        }
    }

    private String buildCandidateProfileJson(CandidateGraph graph) {
        try {
            record ProfileSummary(String primaryRole, List<String> skills, int version) {}
            List<String> skillNames = graph.getSkills() == null ? List.of() :
                    graph.getSkills().stream().map(CandidateSkill::getSkillName).toList();
            return objectMapper.writeValueAsString(
                    new ProfileSummary(graph.getPrimaryRoleCategory(), skillNames, graph.getVersion()));
        } catch (JsonProcessingException e) {
            return "{\"primaryRole\":\"UNKNOWN\",\"skills\":[]}";
        }
    }

    private String buildTopJobsJson(Long userId) {
        try {
            List<Match> topMatches = matchRepository.findByUserId(userId).stream()
                    .filter(m -> !m.isStale())
                    .limit(5)
                    .toList();

            List<Object> jobItems = topMatches.stream()
                    .map(m -> {
                        Optional<Job> job = jobRepository.findById(m.getJobId());
                        if (job.isEmpty()) return null;
                        Job j = job.get();
                        record JobItem(String jobId, String title, String company, double score,
                                       String applyUrl, List<String> missingSkills) {}
                        List<String> missing = m.getExplanation() != null
                                ? m.getExplanation().getMissingSkills() : List.of();
                        return (Object) new JobItem(j.getId(), j.getTitle(), j.getCompanyName(),
                                m.getScore(), j.getApplyUrl(), missing);
                    })
                    .filter(item -> item != null)
                    .toList();

            return objectMapper.writeValueAsString(jobItems);
        } catch (JsonProcessingException e) {
            return "[]";
        }
    }

    private void enqueueReport(String reportId, Long userId, String reason) {
        try {
            record Message(String reportId, Long userId, String reason) {}
            redisQueueConsumer.enqueue(advisorQueueKey,
                    objectMapper.writeValueAsString(new Message(reportId, userId, reason)));
        } catch (JsonProcessingException e) {
            log.error("Failed to enqueue advisor report: reportId={}", reportId, e);
        }
    }

    private AdvisorDto.ReportDetailResponse toDetailResponse(AdvisorReport r) {
        return new AdvisorDto.ReportDetailResponse(
                r.getId(), r.getHeadline(), r.getSummary(),
                mapRecommended(r.getRecommendedJobs()), mapRecommended(r.getApplyNowList()),
                mapGaps(r.getMissingSkills()), mapActions(r.getNextActions()),
                r.getReportType(), r.getStatus(), r.getCreatedAt()
        );
    }

    private AdvisorDto.DashboardResponse toResponse(AdvisorReport r) {
        return new AdvisorDto.DashboardResponse(
                r.getId(), r.getHeadline(), r.getSummary(),
                mapRecommended(r.getRecommendedJobs()), mapRecommended(r.getApplyNowList()),
                mapGaps(r.getMissingSkills()), mapActions(r.getNextActions()),
                r.getReportType(), r.getStatus(),
                r.getStatus() != ReportStatus.READY,
                r.getCreatedAt()
        );
    }

    private List<AdvisorDto.RecommendedJobItem> mapRecommended(List<RecommendedJob> list) {
        if (list == null) return List.of();
        return list.stream().map(j -> new AdvisorDto.RecommendedJobItem(
                j.getJobId(), j.getTitle(), j.getCompanyName(),
                j.getScore(), j.getApplyUrl(), j.getNarrative())).toList();
    }

    private List<AdvisorDto.SkillGapItem> mapGaps(List<SkillGap> list) {
        if (list == null) return List.of();
        return list.stream().map(g -> new AdvisorDto.SkillGapItem(
                g.getSkillName(), g.getPriority(), g.getReason())).toList();
    }

    private List<AdvisorDto.NextActionItem> mapActions(List<NextAction> list) {
        if (list == null) return List.of();
        return list.stream().map(a -> new AdvisorDto.NextActionItem(
                a.getPriority(), a.getType(), a.getDescription(), a.getSkillName())).toList();
    }
}

package com.careeros.domain.advisor.service;

import com.careeros.domain.advisor.dto.AdvisorDto;
import com.careeros.domain.advisor.entity.*;
import com.careeros.domain.advisor.event.AdvisorReportGeneratedEvent;
import com.careeros.domain.advisor.repository.AdvisorReportRepository;
import com.careeros.domain.advisor.repository.RedisAdvisorCacheRepository;
import com.careeros.domain.candidate.entity.CandidateGraph;
import com.careeros.domain.candidate.repository.CandidateGraphRepository;
import com.careeros.global.common.RedisQueueConsumer;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class AdvisorServiceImpl implements AdvisorService {

    private final AdvisorReportRepository reportRepository;
    private final RedisAdvisorCacheRepository advisorCacheRepository;
    private final CandidateGraphRepository graphRepository;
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
            if (report == null) {
                return null;
            }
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
    public void generateReport(String reportId, Long userId, String reason) {
        AdvisorReport report = reportRepository.getByIdOrThrow(reportId);
        CandidateGraph graph = graphRepository.findByUserId(userId).orElse(null);

        if (graph == null) {
            report.fail();
            reportRepository.save(report);
            return;
        }

        try {
            fallback.populate(report, graph, userId);
            reportRepository.save(report);
            eventPublisher.publishEvent(new AdvisorReportGeneratedEvent(userId, reportId, report.getReportType(), reason));
        } catch (Exception e) {
            log.error("Advisor report generation failed: reportId={}", reportId, e);
            report.fail();
            reportRepository.save(report);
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

    private AdvisorDto.DashboardResponse toResponse(AdvisorReport r) {
        List<AdvisorDto.RecommendedJobItem> jobs = r.getRecommendedJobs() == null ? List.of() :
                r.getRecommendedJobs().stream().map(j ->
                        new AdvisorDto.RecommendedJobItem(j.getJobId(), j.getTitle(), j.getCompanyName(),
                                j.getScore(), j.getApplyUrl(), j.getNarrative())).toList();

        List<AdvisorDto.RecommendedJobItem> applyNow = r.getApplyNowList() == null ? List.of() :
                r.getApplyNowList().stream().map(j ->
                        new AdvisorDto.RecommendedJobItem(j.getJobId(), j.getTitle(), j.getCompanyName(),
                                j.getScore(), j.getApplyUrl(), j.getNarrative())).toList();

        List<AdvisorDto.SkillGapItem> gaps = r.getMissingSkills() == null ? List.of() :
                r.getMissingSkills().stream().map(g ->
                        new AdvisorDto.SkillGapItem(g.getSkillName(), g.getPriority(), g.getReason())).toList();

        List<AdvisorDto.NextActionItem> actions = r.getNextActions() == null ? List.of() :
                r.getNextActions().stream().map(a ->
                        new AdvisorDto.NextActionItem(a.getPriority(), a.getType(), a.getDescription(), a.getSkillName())).toList();

        return new AdvisorDto.DashboardResponse(
                r.getId(), r.getHeadline(), r.getSummary(),
                jobs, applyNow, gaps, actions,
                r.getReportType(), r.getStatus(),
                r.getStatus() != ReportStatus.READY,
                r.getCreatedAt()
        );
    }
}

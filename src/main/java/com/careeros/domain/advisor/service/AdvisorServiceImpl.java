package com.careeros.domain.advisor.service;

import com.careeros.domain.advisor.dto.AdvisorDto;
import com.careeros.domain.advisor.entity.*;
import com.careeros.domain.advisor.event.AdvisorReportGeneratedEvent;
import com.careeros.domain.advisor.event.AdvisorReportRequestedEvent;
import com.careeros.domain.advisor.repository.AdvisorReportRepository;
import com.careeros.domain.advisor.repository.RedisAdvisorCacheRepository;
import com.careeros.domain.candidate.entity.CandidateGraph;
import com.careeros.domain.candidate.repository.CandidateGraphRepository;
import com.careeros.domain.resume.entity.Resume;
import com.careeros.domain.resume.entity.ResumeAnalysisResult;
import com.careeros.domain.resume.repository.ResumeRepository;
import com.careeros.global.common.CursorRequest;
import com.careeros.global.common.RedisQueueConsumer;
import com.careeros.global.exception.DomainException;
import com.careeros.global.exception.ErrorCode;
import com.careeros.global.lock.DistributedLock;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class AdvisorServiceImpl implements AdvisorService {

    private final AdvisorReportRepository reportRepository;
    private final RedisAdvisorCacheRepository advisorCacheRepository;
    private final CandidateGraphRepository graphRepository;
    private final AdvisorReportGenerator reportGenerator;
    private final RuleBasedAdvisorFallback fallback;
    private final ApplicationEventPublisher eventPublisher;
    private final RedisQueueConsumer redisQueueConsumer;
    private final ObjectMapper objectMapper;
    private final ResumeRepository resumeRepository;

    @Value("${app.queue.advisor-report}")
    private String advisorQueueKey;

    @Override
    @DistributedLock(key = "'lock:advisor-report:' + #userId", leaseTime = 5000)
    @Transactional
    public AdvisorDto.TriggerResponse triggerReport(Long userId, String reason) {
        if (reportRepository.existsByUserIdAndStatus(userId, ReportStatus.GENERATING)) {
            throw new DomainException(ErrorCode.ADVISOR_REPORT_ALREADY_GENERATING);
        }
        AdvisorReport report = reportRepository.save(
                AdvisorReport.generating(userId, reason != null ? reason : "MANUAL"));
        enqueueReport(report.getId(), userId, reason);
        eventPublisher.publishEvent(new AdvisorReportRequestedEvent(userId, report.getId(), reason != null ? reason : "MANUAL"));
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
    public AdvisorDto.ReportListResponse listReports(Long userId, CursorRequest cursor) {
        int fetchSize = Math.min(cursor.size(), 50) + 1;
        List<AdvisorReport> reports = reportRepository.findByUserIdCursor(userId, cursor.cursor(), fetchSize);
        boolean hasNext = reports.size() > cursor.size();
        List<AdvisorReport> page = hasNext ? reports.subList(0, cursor.size()) : reports;
        String nextCursor = hasNext ? page.get(page.size() - 1).getId() : null;
        List<AdvisorDto.ReportSummary> summaries = page.stream()
                .map(r -> new AdvisorDto.ReportSummary(
                        r.getId(), r.getReportType(), r.getCreatedAt(), r.getStatus() != ReportStatus.READY))
                .toList();
        return new AdvisorDto.ReportListResponse(summaries, nextCursor, hasNext);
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
            ResumeAnalysisResult analysisResult = resumeRepository.findAllByUserId(userId).stream()
                    .filter(Resume::isActive)
                    .findFirst()
                    .map(Resume::getAnalysisResult)
                    .orElse(null);
            boolean aiSucceeded = reportGenerator.tryGenerate(report, graph, userId, analysisResult);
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
                mapSuggestions(r.getResumeSuggestions()), mapRoadmap(r.getLearningRoadmap()),
                r.getReportType(), r.getStatus(), r.getCreatedAt()
        );
    }

    private List<AdvisorDto.ResumeSuggestionItem> mapSuggestions(List<AdvisorReport.ResumeSuggestion> list) {
        if (list == null) return List.of();
        return list.stream().map(s -> new AdvisorDto.ResumeSuggestionItem(
                s.section(), s.current(), s.improved(), s.reason())).toList();
    }

    private List<AdvisorDto.RoadmapWeekItem> mapRoadmap(List<AdvisorReport.RoadmapWeek> list) {
        if (list == null) return List.of();
        return list.stream().map(w -> new AdvisorDto.RoadmapWeekItem(
                w.week(), w.focus(), w.actions())).toList();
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
                g.getSkillName(), g.getPriority(), g.getReason(),
                g.getGapTypeOrDefault().name())).toList();
    }

    private List<AdvisorDto.NextActionItem> mapActions(List<NextAction> list) {
        if (list == null) return List.of();
        return list.stream().map(a -> new AdvisorDto.NextActionItem(
                a.getPriority(), a.getType(), a.getDescription(), a.getSkillName())).toList();
    }
}

package com.careeros.domain.advisor.dto;

import com.careeros.domain.advisor.entity.ReportStatus;
import com.careeros.domain.advisor.entity.ReportType;

import java.time.LocalDateTime;
import java.util.List;

public class AdvisorDto {

    public record TriggerRequest(String reason) {}

    public record TriggerResponse(String reportId, String status) {}

    public record DashboardResponse(
            String reportId,
            String headline,
            String summary,
            List<RecommendedJobItem> recommendedJobs,
            List<RecommendedJobItem> applyNowList,
            List<SkillGapItem> missingSkills,
            List<NextActionItem> nextActions,
            ReportType reportType,
            ReportStatus status,
            boolean stale,
            LocalDateTime createdAt
    ) {}

    public record RecommendedJobItem(
            String jobId, String title, String companyName,
            double score, String applyUrl, String narrative
    ) {}

    public record SkillGapItem(String skillName, int priority, String reason, String gapType) {}

    public record NextActionItem(String priority, String type, String description, String skillName) {}

    public record ResumeSuggestionItem(String section, String current, String improved, String reason) {}

    public record RoadmapWeekItem(int week, String focus, List<String> actions) {}

    public record ReportListResponse(
            List<ReportSummary> reports, String nextCursor, boolean hasNext
    ) {}

    public record ReportSummary(String reportId, ReportType reportType, LocalDateTime createdAt, boolean stale) {}

    public record ReportDetailResponse(
            String reportId,
            String headline,
            String summary,
            List<RecommendedJobItem> recommendedJobs,
            List<RecommendedJobItem> applyNowList,
            List<SkillGapItem> missingSkills,
            List<NextActionItem> nextActions,
            List<ResumeSuggestionItem> resumeSuggestions,
            List<RoadmapWeekItem> learningRoadmap,
            ReportType reportType,
            ReportStatus status,
            LocalDateTime createdAt
    ) {}
}

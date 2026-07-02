package com.careeros.global.ai;

import java.util.List;

public record AdvisorReportPayload(
        String headline,
        String summary,
        List<RecommendedJobItem> recommendedJobs,
        List<SkillGapItem> missingSkills,
        List<NextActionItem> nextActions,
        List<ResumeSuggestionItem> resumeSuggestions,
        List<RoadmapWeekItem> learningRoadmap
) {
    public record RecommendedJobItem(String jobId, String title, String companyName, double score,
                                     String applyUrl, String narrative) {}
    public record SkillGapItem(String skillName, int priority, String reason, String gapType) {}
    public record NextActionItem(String priority, String type, String description, String skillName) {}
    public record ResumeSuggestionItem(String section, String current, String improved, String reason) {}
    public record RoadmapWeekItem(int week, String focus, List<String> actions) {}
}

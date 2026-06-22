package com.careeros.domain.advisor.event;

import com.careeros.domain.advisor.entity.ReportType;

public record AdvisorReportGeneratedEvent(
        Long userId, String reportId, ReportType reportType,
        String triggerReason, int applyNowCount
) {
    public AdvisorReportGeneratedEvent(Long userId, String reportId, ReportType reportType, String triggerReason) {
        this(userId, reportId, reportType, triggerReason, 0);
    }
}

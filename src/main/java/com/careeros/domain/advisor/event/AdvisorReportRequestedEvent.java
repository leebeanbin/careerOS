package com.careeros.domain.advisor.event;

public record AdvisorReportRequestedEvent(
        Long userId,
        String reportId,
        String triggerReason
) {}

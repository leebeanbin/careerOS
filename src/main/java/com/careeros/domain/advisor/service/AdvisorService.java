package com.careeros.domain.advisor.service;

import com.careeros.domain.advisor.dto.AdvisorDto;
import com.careeros.global.common.CursorRequest;

import static com.careeros.domain.advisor.dto.AdvisorDto.*;

public interface AdvisorService {
    TriggerResponse triggerReport(Long userId, String reason);
    DashboardResponse getDashboard(Long userId);
    ReportListResponse listReports(Long userId, CursorRequest cursor);
    ReportDetailResponse getReport(Long userId, String reportId);
    void generateReport(String reportId, Long userId, String reason);
}

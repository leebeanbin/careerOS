package com.careeros.domain.advisor.service;

import com.careeros.domain.advisor.dto.AdvisorDto;

public interface AdvisorService {
    AdvisorDto.TriggerResponse triggerReport(Long userId, String reason);
    AdvisorDto.DashboardResponse getDashboard(Long userId);
    AdvisorDto.ReportListResponse listReports(Long userId, int page, int size);
    void generateReport(String reportId, Long userId, String reason);
}

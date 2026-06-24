package com.careeros.domain.advisor.controller;

import com.careeros.domain.advisor.dto.AdvisorDto;
import com.careeros.domain.advisor.service.AdvisorService;
import com.careeros.global.common.ApiResponse;
import com.careeros.global.common.CursorRequest;
import com.careeros.global.security.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import static com.careeros.domain.advisor.dto.AdvisorDto.*;

@RestController
@RequestMapping("/api/v1/advisor")
@RequiredArgsConstructor
public class AdvisorController {

    private final AdvisorService advisorService;

    @PostMapping("/report")
    public ResponseEntity<ApiResponse<TriggerResponse>> triggerReport(
            @RequestBody(required = false) TriggerRequest request,
            @CurrentUser Long userId) {
        String reason = request != null ? request.reason() : "MANUAL";
        return ResponseEntity.accepted()
                .body(ApiResponse.success(advisorService.triggerReport(userId, reason), "리포트 생성 요청 완료"));
    }

    @GetMapping("/dashboard")
    public ResponseEntity<ApiResponse<DashboardResponse>> getDashboard(
            @CurrentUser Long userId) {
        DashboardResponse dashboard = advisorService.getDashboard(userId);
        return ResponseEntity.ok(ApiResponse.success(dashboard, "어드바이저 대시보드 조회 성공"));
    }

    @GetMapping("/reports")
    public ResponseEntity<ApiResponse<ReportListResponse>> listReports(
            @RequestParam(required = false) String cursor,
            @RequestParam(defaultValue = "10") int size,
            @CurrentUser Long userId) {
        return ResponseEntity.ok(ApiResponse.success(
                advisorService.listReports(userId, CursorRequest.of(cursor, size)), "리포트 목록 조회 성공"));
    }

    @GetMapping("/reports/{reportId}")
    public ResponseEntity<ApiResponse<ReportDetailResponse>> getReport(
            @PathVariable String reportId, @CurrentUser Long userId) {
        return ResponseEntity.ok(ApiResponse.success(
                advisorService.getReport(userId, reportId), "리포트 상세 조회 성공"));
    }
}

package com.careeros.domain.advisor.controller;

import com.careeros.domain.advisor.dto.AdvisorDto;
import com.careeros.domain.advisor.entity.ReportStatus;
import com.careeros.domain.advisor.entity.ReportType;
import com.careeros.domain.advisor.service.AdvisorService;
import com.careeros.global.config.SecurityConfig;
import com.careeros.global.exception.DomainException;
import com.careeros.global.exception.ErrorCode;
import com.careeros.global.security.JwtTokenProvider;
import com.careeros.global.security.RedisTokenRepository;
import com.careeros.support.SecurityTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(AdvisorController.class)
@Import(SecurityConfig.class)
@TestPropertySource(properties = "app.security.enabled=false")
class AdvisorControllerTest {

    @Autowired MockMvc mockMvc;
    @MockBean AdvisorService advisorService;
    @MockBean JwtTokenProvider jwtTokenProvider;
    @MockBean RedisTokenRepository redisTokenRepository;

    @Test
    void triggerReport_returns202() throws Exception {
        when(advisorService.triggerReport(1L, "MANUAL"))
                .thenReturn(new AdvisorDto.TriggerResponse("rep-1", "GENERATING"));

        mockMvc.perform(post("/api/v1/advisor/report")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"MANUAL\"}")
                        .with(SecurityTestSupport.withUser(1L)))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.data.reportId").value("rep-1"))
                .andExpect(jsonPath("$.data.status").value("GENERATING"));
    }

    @Test
    void triggerReport_noBody_usesManualDefault() throws Exception {
        when(advisorService.triggerReport(eq(1L), any())).thenReturn(
                new AdvisorDto.TriggerResponse("rep-2", "GENERATING"));

        mockMvc.perform(post("/api/v1/advisor/report")
                        .with(SecurityTestSupport.withUser(1L)))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.data.reportId").value("rep-2"));
    }

    @Test
    void getDashboard_found_returns200() throws Exception {
        AdvisorDto.DashboardResponse dashboard = new AdvisorDto.DashboardResponse(
                "rep-1", "Java Backend Developer", "You're a strong Java candidate.",
                List.of(), List.of(), List.of(), List.of(),
                ReportType.AI, ReportStatus.READY, false, LocalDateTime.now()
        );
        when(advisorService.getDashboard(1L)).thenReturn(dashboard);

        mockMvc.perform(get("/api/v1/advisor/dashboard")
                        .with(SecurityTestSupport.withUser(1L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.reportId").value("rep-1"))
                .andExpect(jsonPath("$.data.headline").value("Java Backend Developer"))
                .andExpect(jsonPath("$.data.stale").value(false));
    }

    @Test
    void getDashboard_noReport_returnsNullData() throws Exception {
        when(advisorService.getDashboard(1L)).thenReturn(null);

        mockMvc.perform(get("/api/v1/advisor/dashboard")
                        .with(SecurityTestSupport.withUser(1L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").doesNotExist());
    }

    @Test
    void listReports_returns200() throws Exception {
        AdvisorDto.ReportListResponse listResponse = new AdvisorDto.ReportListResponse(
                List.of(new AdvisorDto.ReportSummary("rep-1", ReportType.AI, LocalDateTime.now(), false)),
                null, false
        );
        when(advisorService.listReports(eq(1L), any(com.careeros.global.common.CursorRequest.class))).thenReturn(listResponse);

        mockMvc.perform(get("/api/v1/advisor/reports")
                        .with(SecurityTestSupport.withUser(1L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.reports[0].reportId").value("rep-1"))
                .andExpect(jsonPath("$.data.hasNext").value(false));
    }

    @Test
    void getReport_found_returns200() throws Exception {
        AdvisorDto.ReportDetailResponse detail = new AdvisorDto.ReportDetailResponse(
                "rep-1", "Backend Expert", "Great Java skills.",
                List.of(), List.of(), List.of(), List.of(), List.of(), List.of(),
                ReportType.AI, ReportStatus.READY, LocalDateTime.now()
        );
        when(advisorService.getReport(1L, "rep-1")).thenReturn(detail);

        mockMvc.perform(get("/api/v1/advisor/reports/rep-1")
                        .with(SecurityTestSupport.withUser(1L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.reportId").value("rep-1"))
                .andExpect(jsonPath("$.data.headline").value("Backend Expert"))
                .andExpect(jsonPath("$.data.status").value("READY"));
    }

    @Test
    void getReport_notFound_returns404() throws Exception {
        when(advisorService.getReport(1L, "missing"))
                .thenThrow(new DomainException(ErrorCode.ADVISOR_REPORT_NOT_FOUND));

        mockMvc.perform(get("/api/v1/advisor/reports/missing")
                        .with(SecurityTestSupport.withUser(1L)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("A001"));
    }

    @Test
    void getReport_wrongOwner_returns403() throws Exception {
        when(advisorService.getReport(2L, "rep-1"))
                .thenThrow(new DomainException(ErrorCode.FORBIDDEN));

        mockMvc.perform(get("/api/v1/advisor/reports/rep-1")
                        .with(SecurityTestSupport.withUser(2L)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("E003"));
    }
}

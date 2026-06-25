package com.careeros.domain.job.controller;

import com.careeros.domain.job.dto.JobDto;
import com.careeros.domain.job.service.JobService;
import com.careeros.global.common.CursorResponse;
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
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(JobController.class)
@Import(SecurityConfig.class)
@TestPropertySource(properties = "app.security.enabled=false")
class JobControllerTest {

    @Autowired MockMvc mockMvc;
    @MockBean JobService jobService;
    @MockBean JwtTokenProvider jwtTokenProvider;
    @MockBean RedisTokenRepository redisTokenRepository;

    @Test
    void searchJobs_noFilter_returns200() throws Exception {
        when(jobService.searchJobs(any(), any()))
                .thenReturn(new CursorResponse<>(List.of(
                        new JobDto.SearchItem("job-1", "Backend Engineer", "Corp",
                                "US", "REMOTE", "FULL_TIME", "GREENHOUSE",
                                null, true, null)
                ), null, false));

        mockMvc.perform(get("/api/v1/jobs")
                        .with(SecurityTestSupport.withUser(1L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].jobId").value("job-1"))
                .andExpect(jsonPath("$.data.hasNext").value(false));
    }

    @Test
    void searchJobs_withKeyword_returns200() throws Exception {
        when(jobService.searchJobs(any(), any()))
                .thenReturn(CursorResponse.empty());

        mockMvc.perform(get("/api/v1/jobs")
                        .param("keyword", "spring boot")
                        .param("country", "KR")
                        .with(SecurityTestSupport.withUser(1L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items").isArray());
    }

    @Test
    void getJob_found_returns200() throws Exception {
        when(jobService.getJob(eq("job-1"), any()))
                .thenReturn(new JobDto.DetailResponse(
                        "job-1", "Backend Engineer", new JobDto.CompanyInfo("Corp"),
                        "desc", List.of(), List.of(),
                        "US", "REMOTE", "FULL_TIME", "JUNIOR", "BACKEND_ENGINEER",
                        "GREENHOUSE", "https://apply.com"
                ));

        mockMvc.perform(get("/api/v1/jobs/job-1")
                        .with(SecurityTestSupport.withUser(1L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.jobId").value("job-1"))
                .andExpect(jsonPath("$.data.company.name").value("Corp"))
                .andExpect(jsonPath("$.data.applyUrl").value("https://apply.com"));
    }

    @Test
    void getJob_notFound_returns404() throws Exception {
        when(jobService.getJob(eq("missing"), any()))
                .thenThrow(new DomainException(ErrorCode.JOB_NOT_FOUND));

        mockMvc.perform(get("/api/v1/jobs/missing")
                        .with(SecurityTestSupport.withUser(1L)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("J001"));
    }

    @Test
    void applyClick_activeJob_returns200() throws Exception {
        when(jobService.recordApplyClick(eq("job-1"), any()))
                .thenReturn(new JobDto.ApplyClickResponse("job-1", "https://apply.com"));

        mockMvc.perform(post("/api/v1/jobs/job-1/apply-click")
                        .with(SecurityTestSupport.withUser(1L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.applyUrl").value("https://apply.com"));
    }

    @Test
    void applyClick_expiredJob_returns422() throws Exception {
        when(jobService.recordApplyClick(eq("expired"), any()))
                .thenThrow(new DomainException(ErrorCode.JOB_NOT_FOUND, "만료된 공고입니다."));

        mockMvc.perform(post("/api/v1/jobs/expired/apply-click")
                        .with(SecurityTestSupport.withUser(1L)))
                .andExpect(status().isNotFound());
    }

    @Test
    void getJobsForAdmin_asAdmin_returns200() throws Exception {
        when(jobService.searchJobsForAdmin(any()))
                .thenReturn(new CursorResponse<>(List.of(
                        new JobDto.AdminJobItem("job-1", "Backend Engineer", "Corp", "US", "GREENHOUSE", "ACTIVE", null, null)
                ), null, false));

        mockMvc.perform(get("/api/v1/jobs/admin")
                        .with(SecurityTestSupport.withUser(1L, com.careeros.domain.user.entity.UserRole.ADMIN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].jobId").value("job-1"));
    }

    @Test
    void getJobsForAdmin_asUser_returns403() throws Exception {
        mockMvc.perform(get("/api/v1/jobs/admin")
                        .with(SecurityTestSupport.withUser(1L, com.careeros.domain.user.entity.UserRole.USER)))
                .andExpect(status().isForbidden());
    }

    @Test
    void updateJobStatus_asAdmin_returns200() throws Exception {
        when(jobService.updateJobStatus(eq("job-1"), eq(com.careeros.domain.job.entity.JobStatus.ACTIVE)))
                .thenReturn(new JobDto.AdminJobItem("job-1", "Backend Engineer", "Corp", "US", "GREENHOUSE", "ACTIVE", null, null));

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch("/api/v1/jobs/job-1/status")
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"ACTIVE\"}")
                        .with(SecurityTestSupport.withUser(1L, com.careeros.domain.user.entity.UserRole.ADMIN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ACTIVE"));
    }

    @Test
    void updateJobStatus_asUser_returns403() throws Exception {
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch("/api/v1/jobs/job-1/status")
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"ACTIVE\"}")
                        .with(SecurityTestSupport.withUser(1L, com.careeros.domain.user.entity.UserRole.USER)))
                .andExpect(status().isForbidden());
    }

    @Test
    void findSimilarJobs_returns200WithList() throws Exception {
        when(jobService.findSimilarJobs(eq("job-1"), any(), anyInt()))
                .thenReturn(List.of(
                        new JobDto.SearchItem("job-2", "Frontend Engineer", "Corp",
                                "US", "REMOTE", "FULL_TIME", "GREENHOUSE",
                                null, true, null)));

        mockMvc.perform(get("/api/v1/jobs/job-1/similar")
                        .with(SecurityTestSupport.withUser(1L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].jobId").value("job-2"));
    }

    @Test
    void getSavedJobs_returns200WithCursor() throws Exception {
        when(jobService.getSavedJobs(any(), any(), anyInt()))
                .thenReturn(new CursorResponse<>(
                        List.of(new JobDto.SearchItem("job-1", "Backend Engineer", "Corp",
                                "KR", "HYBRID", "FULL_TIME", "GREENHOUSE",
                                null, true, null)),
                        "cursor-token", true));

        mockMvc.perform(get("/api/v1/jobs/saved")
                        .with(SecurityTestSupport.withUser(1L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].jobId").value("job-1"))
                .andExpect(jsonPath("$.data.hasNext").value(true))
                .andExpect(jsonPath("$.data.nextCursor").value("cursor-token"));
    }
}

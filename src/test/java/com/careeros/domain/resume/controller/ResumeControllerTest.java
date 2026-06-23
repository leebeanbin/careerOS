package com.careeros.domain.resume.controller;

import com.careeros.domain.resume.dto.ResumeDto;
import com.careeros.domain.resume.entity.ResumeStatus;
import com.careeros.domain.resume.service.ResumeLayoutReviewService;
import com.careeros.domain.resume.service.ResumeService;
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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ResumeController.class)
@Import(SecurityConfig.class)
@TestPropertySource(properties = "app.security.enabled=false")
class ResumeControllerTest {

    @Autowired
    MockMvc mockMvc;

    @MockBean
    ResumeService resumeService;

    @MockBean
    ResumeLayoutReviewService resumeLayoutReviewService;

    @MockBean
    JwtTokenProvider jwtTokenProvider;

    @MockBean
    RedisTokenRepository redisTokenRepository;

    @Test
    void upload_validPdf_returns200() throws Exception {
        when(resumeService.uploadResume(eq(1L), any()))
                .thenReturn(new ResumeDto.UploadResponse("resume-id-1", ResumeStatus.UPLOADED, true));

        MockMultipartFile file = new MockMultipartFile(
                "file", "resume.pdf", MediaType.APPLICATION_PDF_VALUE, "pdf-content".getBytes());

        mockMvc.perform(multipart("/api/v1/resumes")
                        .file(file)
                        .with(SecurityTestSupport.withUser(1L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCESS"))
                .andExpect(jsonPath("$.data.resumeId").value("resume-id-1"))
                .andExpect(jsonPath("$.data.analysisQueued").value(true));
    }

    @Test
    void upload_missingFile_returns400() throws Exception {
        when(resumeService.uploadResume(eq(1L), any()))
                .thenThrow(new DomainException(ErrorCode.INVALID_REQUEST, "파일이 없습니다."));

        MockMultipartFile emptyFile = new MockMultipartFile(
                "file", "empty.pdf", MediaType.APPLICATION_PDF_VALUE, new byte[0]);

        mockMvc.perform(multipart("/api/v1/resumes")
                        .file(emptyFile)
                        .with(SecurityTestSupport.withUser(1L)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("E001"));
    }

    @Test
    void upload_fileTooLarge_returns400() throws Exception {
        when(resumeService.uploadResume(eq(1L), any()))
                .thenThrow(new DomainException(ErrorCode.RESUME_TOO_LARGE));

        MockMultipartFile file = new MockMultipartFile(
                "file", "big.pdf", MediaType.APPLICATION_PDF_VALUE, "big-content".getBytes());

        mockMvc.perform(multipart("/api/v1/resumes")
                        .file(file)
                        .with(SecurityTestSupport.withUser(1L)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("C005"));
    }

    @Test
    void layoutReview_validResume_returns200() throws Exception {
        when(resumeLayoutReviewService.review(eq("resume-1"), eq(1L)))
                .thenReturn(new ResumeDto.LayoutReviewResponse(
                        "resume-1", "GOOD",
                        List.of("Clear structure"), List.of("Add more whitespace"),
                        true, "gpt-4o"));

        mockMvc.perform(get("/api/v1/resumes/resume-1/layout-review")
                        .with(SecurityTestSupport.withUser(1L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.resumeId").value("resume-1"))
                .andExpect(jsonPath("$.data.overallRating").value("GOOD"))
                .andExpect(jsonPath("$.data.atsCompatible").value(true));
    }

    @Test
    void layoutReview_otherUsersResume_returns403() throws Exception {
        when(resumeLayoutReviewService.review(eq("resume-1"), eq(1L)))
                .thenThrow(new DomainException(ErrorCode.FORBIDDEN));

        mockMvc.perform(get("/api/v1/resumes/resume-1/layout-review")
                        .with(SecurityTestSupport.withUser(1L)))
                .andExpect(status().isForbidden());
    }

    @Test
    void layoutReview_unknownResume_returns404() throws Exception {
        when(resumeLayoutReviewService.review(eq("no-such"), eq(1L)))
                .thenThrow(new DomainException(ErrorCode.RESUME_NOT_FOUND));

        mockMvc.perform(get("/api/v1/resumes/no-such/layout-review")
                        .with(SecurityTestSupport.withUser(1L)))
                .andExpect(status().isNotFound());
    }
}

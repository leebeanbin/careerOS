package com.careeros.domain.resume.controller;

import com.careeros.domain.resume.dto.ResumeDto;
import com.careeros.domain.resume.entity.ResumeAnalysisResult;
import com.careeros.domain.resume.entity.ResumeStatus;
import com.fasterxml.jackson.databind.ObjectMapper;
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
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ResumeController.class)
@Import(SecurityConfig.class)
@TestPropertySource(properties = "app.security.enabled=false")
class ResumeControllerTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;

    @MockBean
    ResumeService resumeService;

    @MockBean
    ResumeLayoutReviewService resumeLayoutReviewService;

    @MockBean
    JwtTokenProvider jwtTokenProvider;

    @MockBean
    RedisTokenRepository redisTokenRepository;

    @Test
    void upload_validPdf_returns201() throws Exception {
        when(resumeService.uploadResume(eq(1L), any()))
                .thenReturn(new ResumeDto.UploadResponse("resume-id-1", ResumeStatus.UPLOADED, true));

        MockMultipartFile file = new MockMultipartFile(
                "file", "resume.pdf", MediaType.APPLICATION_PDF_VALUE, "pdf-content".getBytes());

        mockMvc.perform(multipart("/api/v1/resumes")
                        .file(file)
                        .with(SecurityTestSupport.withUser(1L)))
                .andExpect(status().isCreated())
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

    @Test
    void list_returns200() throws Exception {
        when(resumeService.list(1L))
                .thenReturn(new ResumeDto.ListResponse(List.of(
                        new ResumeDto.ListItem("r1", "resume.pdf", ResumeStatus.ANALYZED, true, null)
                )));

        mockMvc.perform(get("/api/v1/resumes")
                        .with(SecurityTestSupport.withUser(1L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].resumeId").value("r1"))
                .andExpect(jsonPath("$.data.items[0].active").value(true));
    }

    @Test
    void getDetail_returns200() throws Exception {
        when(resumeService.getDetail(1L, "r1"))
                .thenReturn(new ResumeDto.DetailResponse("r1", "resume.pdf", ResumeStatus.ANALYZED, true, 1024L, null, null));

        mockMvc.perform(get("/api/v1/resumes/r1")
                        .with(SecurityTestSupport.withUser(1L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.resumeId").value("r1"));
    }

    @Test
    void getDetail_otherUser_returns403() throws Exception {
        when(resumeService.getDetail(1L, "r1"))
                .thenThrow(new DomainException(ErrorCode.FORBIDDEN));

        mockMvc.perform(get("/api/v1/resumes/r1")
                        .with(SecurityTestSupport.withUser(1L)))
                .andExpect(status().isForbidden());
    }

    @Test
    void getAnalysis_returns200() throws Exception {
        when(resumeService.getAnalysis(1L, "r1"))
                .thenReturn(new ResumeDto.AnalysisResponse("r1", ResumeStatus.ANALYZED,
                        null, List.of("Java", "Spring"), List.of(), List.of(), List.of(), List.of()));

        mockMvc.perform(get("/api/v1/resumes/r1/analysis")
                        .with(SecurityTestSupport.withUser(1L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.skills[0]").value("Java"));
    }

    @Test
    void setActive_returns200() throws Exception {
        when(resumeService.setActive(1L, "r1"))
                .thenReturn(new ResumeDto.SetActiveResponse("r1", true));

        mockMvc.perform(patch("/api/v1/resumes/r1/active")
                        .with(SecurityTestSupport.withUser(1L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.active").value(true));
    }

    @Test
    void setActive_notAnalyzed_returns422() throws Exception {
        when(resumeService.setActive(1L, "r1"))
                .thenThrow(new DomainException(ErrorCode.INVALID_RESUME_STATUS));

        mockMvc.perform(patch("/api/v1/resumes/r1/active")
                        .with(SecurityTestSupport.withUser(1L)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("C003"));
    }

    @Test
    void deleteResume_returns204() throws Exception {
        doNothing().when(resumeService).deleteResume(1L, "r1");

        mockMvc.perform(delete("/api/v1/resumes/r1")
                        .with(SecurityTestSupport.withUser(1L)))
                .andExpect(status().isNoContent());
    }

    @Test
    void deleteResume_activeResume_returns400() throws Exception {
        doThrow(new DomainException(ErrorCode.INVALID_RESUME_STATUS, "활성 이력서는 삭제할 수 없습니다."))
                .when(resumeService).deleteResume(1L, "r1");

        mockMvc.perform(delete("/api/v1/resumes/r1")
                        .with(SecurityTestSupport.withUser(1L)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("C003"));
    }

    @Test
    void confirmProfile_200_returns_updated_analysis() throws Exception {
        var basics = new ResumeAnalysisResult.Basics("홍길동", "hong@test.com", null, null, null, null);
        var req = new ResumeDto.ProfileUpdateRequest(basics, List.of(), List.of(), List.of());

        when(resumeService.confirmProfile(eq(1L), eq("r1"), any()))
                .thenReturn(new ResumeDto.AnalysisResponse(
                        "r1", ResumeStatus.ANALYZED, basics,
                        List.of(), List.of(), List.of(), List.of(), List.of()));

        mockMvc.perform(patch("/api/v1/resumes/r1/profile")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .with(SecurityTestSupport.withUser(1L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ANALYZED"))
                .andExpect(jsonPath("$.data.basics.name").value("홍길동"));
    }

    @Test
    void confirmProfile_403_wrong_owner() throws Exception {
        var basics = new ResumeAnalysisResult.Basics("홍길동", "hong@test.com", null, null, null, null);
        var req = new ResumeDto.ProfileUpdateRequest(basics, List.of(), List.of(), List.of());

        when(resumeService.confirmProfile(eq(1L), eq("r1"), any()))
                .thenThrow(new DomainException(ErrorCode.FORBIDDEN));

        mockMvc.perform(patch("/api/v1/resumes/r1/profile")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .with(SecurityTestSupport.withUser(1L)))
                .andExpect(status().isForbidden());
    }

    @Test
    void confirmProfile_422_not_NEEDS_REVIEW_status() throws Exception {
        var basics = new ResumeAnalysisResult.Basics("홍길동", "hong@test.com", null, null, null, null);
        var req = new ResumeDto.ProfileUpdateRequest(basics, List.of(), List.of(), List.of());

        when(resumeService.confirmProfile(eq(1L), eq("r1"), any()))
                .thenThrow(new DomainException(ErrorCode.INVALID_RESUME_STATUS, "NEEDS_REVIEW 상태 필요"));

        mockMvc.perform(patch("/api/v1/resumes/r1/profile")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .with(SecurityTestSupport.withUser(1L)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("C003"));
    }

    @Test
    void download_returnsOkWithContentDispositionHeader() throws Exception {
        byte[] pdfBytes = "fake-pdf".getBytes();
        when(resumeService.downloadResume(1L, "r1"))
                .thenReturn(new ResumeDto.DownloadData("my-resume.pdf", pdfBytes));

        mockMvc.perform(get("/api/v1/resumes/r1/download")
                        .with(SecurityTestSupport.withUser(1L)))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "application/pdf"))
                .andExpect(header().string("Content-Disposition", containsString("my-resume.pdf")));
    }
}

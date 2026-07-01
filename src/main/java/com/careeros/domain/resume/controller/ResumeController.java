package com.careeros.domain.resume.controller;

import com.careeros.domain.resume.dto.ResumeDto;
import com.careeros.domain.resume.service.ResumeLayoutReviewService;
import com.careeros.domain.resume.service.ResumeService;
import com.careeros.global.common.ApiResponse;
import com.careeros.global.security.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import jakarta.validation.Valid;

import java.nio.charset.StandardCharsets;

@RestController
@RequestMapping("/api/v1/resumes")
@RequiredArgsConstructor
public class ResumeController {

    private final ResumeService resumeService;
    private final ResumeLayoutReviewService resumeLayoutReviewService;

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<ResumeDto.UploadResponse>> upload(
            @CurrentUser Long userId,
            @RequestPart("file") MultipartFile file) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(resumeService.uploadResume(userId, file), "이력서가 업로드되었습니다."));
    }

    @GetMapping
    public ApiResponse<ResumeDto.ListResponse> list(@CurrentUser Long userId) {
        return ApiResponse.success(resumeService.list(userId), "이력서 목록을 조회했습니다.");
    }

    @GetMapping("/{resumeId}")
    public ApiResponse<ResumeDto.DetailResponse> getDetail(
            @CurrentUser Long userId,
            @PathVariable String resumeId) {
        return ApiResponse.success(resumeService.getDetail(userId, resumeId), "이력서 상세를 조회했습니다.");
    }

    @GetMapping("/{resumeId}/analysis")
    public ApiResponse<ResumeDto.AnalysisResponse> getAnalysis(
            @CurrentUser Long userId,
            @PathVariable String resumeId) {
        return ApiResponse.success(resumeService.getAnalysis(userId, resumeId), "이력서 분석 결과를 조회했습니다.");
    }

    @PatchMapping("/{resumeId}/profile")
    public ApiResponse<ResumeDto.AnalysisResponse> confirmProfile(
            @CurrentUser Long userId,
            @PathVariable String resumeId,
            @RequestBody @Valid ResumeDto.ProfileUpdateRequest request) {
        return ApiResponse.success(
                resumeService.confirmProfile(userId, resumeId, request), "이력서가 확정되었습니다.");
    }

    @PatchMapping("/{resumeId}/active")
    public ApiResponse<ResumeDto.SetActiveResponse> setActive(
            @CurrentUser Long userId,
            @PathVariable String resumeId) {
        return ApiResponse.success(resumeService.setActive(userId, resumeId), "이력서가 활성화되었습니다.");
    }

    @DeleteMapping("/{resumeId}")
    public ResponseEntity<Void> delete(
            @CurrentUser Long userId,
            @PathVariable String resumeId) {
        resumeService.deleteResume(userId, resumeId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{resumeId}/download")
    public ResponseEntity<byte[]> download(
            @CurrentUser Long userId,
            @PathVariable String resumeId) {
        ResumeDto.DownloadData data = resumeService.downloadResume(userId, resumeId);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.setContentDisposition(ContentDisposition.attachment()
                .filename(data.fileName(), StandardCharsets.UTF_8)
                .build());
        return ResponseEntity.ok().headers(headers).body(data.content());
    }

    @GetMapping("/{resumeId}/layout-review")
    public ApiResponse<ResumeDto.LayoutReviewResponse> layoutReview(
            @CurrentUser Long userId,
            @PathVariable String resumeId) {
        return ApiResponse.success(resumeLayoutReviewService.review(resumeId, userId), "이력서 레이아웃 분석 결과를 조회했습니다.");
    }
}

package com.careeros.domain.job.controller;

import com.careeros.domain.job.dto.JobDto;
import com.careeros.domain.job.dto.JobSearchQuery;
import com.careeros.domain.job.dto.JobAdminSearchQuery;
import com.careeros.domain.job.entity.EmploymentType;
import com.careeros.domain.job.entity.ExperienceLevel;
import com.careeros.domain.job.entity.RemoteType;
import com.careeros.domain.job.entity.RoleCategory;
import com.careeros.domain.job.service.JobService;
import com.careeros.global.common.ApiResponse;
import com.careeros.global.common.CursorResponse;
import com.careeros.global.security.CurrentUser;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/jobs")
@RequiredArgsConstructor
public class JobController {

    private final JobService jobService;

    @GetMapping
    public ApiResponse<CursorResponse<JobDto.SearchItem>> searchJobs(
            @CurrentUser Long userId,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String country,
            @RequestParam(required = false) RoleCategory roleCategory,
            @RequestParam(required = false) EmploymentType employmentType,
            @RequestParam(required = false) RemoteType remoteType,
            @RequestParam(required = false) ExperienceLevel experienceLevel,
            @RequestParam(required = false) String source,
            @RequestParam(required = false) String skill,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String cursor,
            @RequestParam(defaultValue = "false") boolean semantic) {

        JobSearchQuery query = new JobSearchQuery(
                keyword, country, roleCategory, employmentType,
                remoteType, experienceLevel, source, skill, size, userId, semantic);

        return ApiResponse.success(jobService.searchJobs(query, cursor), "공고 목록을 조회했습니다.");
    }

    @GetMapping("/{jobId}")
    public ApiResponse<JobDto.DetailResponse> getJob(
            @CurrentUser Long userId,
            @PathVariable String jobId) {
        return ApiResponse.success(jobService.getJob(jobId, userId), "공고 상세를 조회했습니다.");
    }

    @PostMapping("/{jobId}/apply-click")
    public ApiResponse<JobDto.ApplyClickResponse> applyClick(
            @CurrentUser Long userId,
            @PathVariable String jobId) {
        return ApiResponse.success(jobService.recordApplyClick(jobId, userId), "지원 링크를 반환했습니다.");
    }

    @PostMapping("/{jobId}/save")
    public ResponseEntity<Void> saveJob(@CurrentUser Long userId, @PathVariable String jobId) {
        jobService.saveJob(jobId, userId);
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    @DeleteMapping("/{jobId}/save")
    public ResponseEntity<Void> unsaveJob(@CurrentUser Long userId, @PathVariable String jobId) {
        jobService.unsaveJob(jobId, userId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/saved")
    public ApiResponse<com.careeros.global.common.CursorResponse<JobDto.SearchItem>> getSavedJobs(
            @CurrentUser Long userId,
            @RequestParam(required = false) String cursor,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.success(jobService.getSavedJobs(userId, cursor, size), "저장 공고 목록을 조회했습니다.");
    }

    @GetMapping("/{jobId}/similar")
    public ApiResponse<java.util.List<JobDto.SearchItem>> findSimilarJobs(
            @CurrentUser Long userId,
            @PathVariable String jobId,
            @RequestParam(defaultValue = "10") int size) {
        return ApiResponse.success(jobService.findSimilarJobs(jobId, userId, size), "유사 공고 목록을 조회했습니다.");
    }

    @PostMapping
    @org.springframework.security.access.prepost.PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<JobDto.AdminJobItem>> createJob(
            @Valid @RequestBody JobDto.CreateJobRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(jobService.createJob(request), "공고가 등록되었습니다."));
    }

    @GetMapping("/admin")
    @org.springframework.security.access.prepost.PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<CursorResponse<JobDto.AdminJobItem>> getJobsForAdmin(
            @RequestParam(required = false) com.careeros.domain.job.entity.JobStatus status,
            @RequestParam(required = false) String source,
            @RequestParam(required = false) String cursor,
            @RequestParam(defaultValue = "20") int size) {
        JobAdminSearchQuery query = JobAdminSearchQuery.of(status, source, cursor, size);
        return ApiResponse.success(jobService.searchJobsForAdmin(query), "공고 목록 조회가 완료되었습니다.");
    }

    @PatchMapping("/{jobId}/status")
    @org.springframework.security.access.prepost.PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<JobDto.AdminJobItem> updateJobStatus(
            @PathVariable String jobId,
            @Valid @RequestBody JobDto.UpdateJobStatusRequest request) {
        com.careeros.domain.job.entity.JobStatus status = com.careeros.domain.job.entity.JobStatus.valueOf(request.status());
        return ApiResponse.success(jobService.updateJobStatus(jobId, status), "공고 상태가 변경되었습니다.");
    }
}

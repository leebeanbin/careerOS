package com.careeros.domain.job.service;

import com.careeros.domain.job.dto.JobDto;
import com.careeros.domain.job.dto.JobSearchQuery;
import com.careeros.global.common.CursorResponse;

public interface JobService {
    CursorResponse<JobDto.SearchItem> searchJobs(JobSearchQuery query, String cursor);
    JobDto.DetailResponse getJob(String jobId, Long userId);
    JobDto.ApplyClickResponse recordApplyClick(String jobId, Long userId);
    void saveJob(String jobId, Long userId);
    void unsaveJob(String jobId, Long userId);
    CursorResponse<JobDto.SearchItem> getSavedJobs(Long userId, String cursor, int size);
    java.util.List<JobDto.SearchItem> findSimilarJobs(String jobId, Long userId, int limit);
    CursorResponse<JobDto.AdminJobItem> searchJobsForAdmin(com.careeros.domain.job.dto.JobAdminSearchQuery query);
    JobDto.AdminJobItem updateJobStatus(String jobId, com.careeros.domain.job.entity.JobStatus status);
    JobDto.AdminJobItem createJob(JobDto.CreateJobRequest request);
}

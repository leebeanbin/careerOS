package com.careeros.domain.job.service;

import com.careeros.domain.job.dto.JobAdminSearchQuery;
import com.careeros.domain.job.dto.JobDto;
import com.careeros.domain.job.dto.JobSearchQuery;
import com.careeros.domain.job.entity.JobStatus;
import com.careeros.global.common.CursorResponse;

import java.util.List;

public interface JobService {
    CursorResponse<JobDto.SearchItem> searchJobs(JobSearchQuery query, String cursor);
    JobDto.DetailResponse getJob(String jobId, Long userId);
    JobDto.ApplyClickResponse recordApplyClick(String jobId, Long userId);
    void saveJob(String jobId, Long userId);
    void unsaveJob(String jobId, Long userId);
    CursorResponse<JobDto.SearchItem> getSavedJobs(Long userId, String cursor, int size);
    List<JobDto.SearchItem> findSimilarJobs(String jobId, Long userId, int limit);
    CursorResponse<JobDto.AdminJobItem> searchJobsForAdmin(JobAdminSearchQuery query);
    JobDto.AdminJobItem updateJobStatus(String jobId, JobStatus status);
    JobDto.AdminJobItem createJob(JobDto.CreateJobRequest request);
}

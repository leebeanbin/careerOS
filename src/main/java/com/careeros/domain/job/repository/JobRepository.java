package com.careeros.domain.job.repository;

import com.careeros.domain.job.dto.JobAdminSearchQuery;
import com.careeros.domain.job.dto.JobSearchQuery;
import com.careeros.domain.job.entity.Job;
import com.careeros.domain.job.entity.JobStatus;
import com.careeros.domain.job.entity.RoleCategory;
import com.careeros.global.exception.DomainException;
import com.careeros.global.exception.ErrorCode;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface JobRepository {
    Job save(Job job);
    Optional<Job> findById(String id);
    List<Job> findByIds(List<String> ids);
    List<Job> findByStatus(JobStatus status);
    List<Job> searchJobs(JobSearchQuery query, String lastId, int limit);
    Optional<Job> findBySourceAndSourceJobId(String source, String sourceJobId);
    List<Job> findSimilarJobs(List<Double> embedding, String excludeJobId, int limit);
    List<Job> findActiveCreatedSince(LocalDateTime since);
    List<Job> searchJobsForAdmin(JobAdminSearchQuery query, String lastId, int limit);

    /** Bounded, role-prefiltered scan for match discovery — never findAll()-then-cap in Java. */
    List<Job> findActiveForDiscovery(List<RoleCategory> roleCategories, int limit);

    default Job getByIdOrThrow(String id) {
        return findById(id).orElseThrow(
                () -> new DomainException(ErrorCode.JOB_NOT_FOUND, "공고를 찾을 수 없습니다."));
    }
}

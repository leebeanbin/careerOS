package com.careeros.domain.job.repository;

import com.careeros.domain.job.entity.JobNormalizationStatus;
import com.careeros.domain.job.entity.JobSource;
import com.careeros.domain.job.entity.RawJob;
import com.careeros.global.exception.DomainException;
import com.careeros.global.exception.ErrorCode;

import java.util.List;
import java.util.Optional;

public interface RawJobRepository {
    RawJob save(RawJob rawJob);
    Optional<RawJob> findById(String id);
    Optional<RawJob> findBySourceAndSourceJobId(JobSource source, String sourceJobId);
    List<RawJob> findByNormalizationStatus(JobNormalizationStatus status);

    default RawJob getByIdOrThrow(String id) {
        return findById(id).orElseThrow(
                () -> new DomainException(ErrorCode.JOB_NOT_FOUND, "RawJob을 찾을 수 없습니다."));
    }
}

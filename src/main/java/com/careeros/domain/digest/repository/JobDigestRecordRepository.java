package com.careeros.domain.digest.repository;

import com.careeros.domain.digest.entity.JobDigestRecord;

import java.time.LocalDate;

public interface JobDigestRecordRepository {
    boolean existsByJobIdAndDigestDate(String jobId, LocalDate digestDate);
    JobDigestRecord save(JobDigestRecord record);
}

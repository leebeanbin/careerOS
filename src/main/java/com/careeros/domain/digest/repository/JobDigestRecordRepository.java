package com.careeros.domain.digest.repository;

import com.careeros.domain.digest.entity.JobDigestRecord;

import java.time.LocalDate;
import java.util.Collection;
import java.util.Set;

public interface JobDigestRecordRepository {
    boolean existsByJobIdAndDigestDate(String jobId, LocalDate digestDate);
    Set<String> findSentJobIds(Collection<String> jobIds, LocalDate digestDate);
    JobDigestRecord save(JobDigestRecord record);
}

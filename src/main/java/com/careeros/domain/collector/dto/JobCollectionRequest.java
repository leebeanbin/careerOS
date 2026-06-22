package com.careeros.domain.collector.dto;

import com.careeros.domain.job.entity.JobSource;

import java.time.LocalDateTime;

public record JobCollectionRequest(
        JobSource source,
        boolean force,
        LocalDateTime updatedAfter,
        int pageSize
) {
    public JobCollectionRequest {
        if (pageSize <= 0) pageSize = 100;
    }

    public static JobCollectionRequest of(JobSource source) {
        return new JobCollectionRequest(source, false, null, 100);
    }
}

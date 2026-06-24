package com.careeros.domain.job.dto;

import com.careeros.domain.job.entity.JobStatus;
import com.careeros.global.common.CursorRequest;

public record JobAdminSearchQuery(
        JobStatus status,
        String source,
        CursorRequest cursorRequest
) {
    public static JobAdminSearchQuery of(JobStatus status, String source, String cursor, Integer size) {
        return new JobAdminSearchQuery(status, source, CursorRequest.of(cursor, size));
    }
}

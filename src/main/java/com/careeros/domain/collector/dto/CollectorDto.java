package com.careeros.domain.collector.dto;

import com.careeros.domain.collector.entity.CollectionRunStatus;
import com.careeros.domain.job.entity.JobSource;

import java.time.LocalDateTime;
import java.util.List;

public class CollectorDto {

    public record RunRequest(List<JobSource> sources, boolean force) {}

    public record RunResponse(
            String runId,
            JobSource source,
            CollectionRunStatus status,
            int collectedCount,
            int upsertedCount,
            int failedCount,
            List<String> warnings,
            LocalDateTime startedAt,
            LocalDateTime completedAt
    ) {}

    public record RunHistoryItem(
            String runId,
            String source,
            String status,
            int collectedCount,
            int upsertedCount,
            int failedCount,
            LocalDateTime startedAt,
            LocalDateTime completedAt
    ) {}
}

package com.careeros.domain.collector.dto;

import com.careeros.domain.job.entity.JobSource;

import java.util.List;

public record CollectionResult(
        JobSource source,
        List<RawJobPayload> payloads,
        int successCount,
        int failedCount,
        List<String> warnings
) {
    public static CollectionResult of(JobSource source, List<RawJobPayload> payloads, List<String> warnings) {
        return new CollectionResult(source, payloads, payloads.size(), 0, warnings);
    }

    public static CollectionResult empty(JobSource source) {
        return new CollectionResult(source, List.of(), 0, 0, List.of());
    }
}

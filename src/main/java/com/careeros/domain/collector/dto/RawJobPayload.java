package com.careeros.domain.collector.dto;

import com.careeros.domain.job.entity.JobSource;

import java.time.LocalDateTime;

public record RawJobPayload(
        JobSource source,
        String sourceJobId,
        String title,
        String companyName,
        String description,
        String country,
        String sourceUrl,
        String applyUrl,
        String contentHash,
        String rawPayload,
        LocalDateTime collectedAt
) {}

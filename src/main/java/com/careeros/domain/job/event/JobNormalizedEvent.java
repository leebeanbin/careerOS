package com.careeros.domain.job.event;

public record JobNormalizedEvent(String jobId, String rawJobId, String source) {}

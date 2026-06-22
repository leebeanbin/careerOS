package com.careeros.domain.job.event;

public record JobExpiredEvent(String jobId, String source) {}

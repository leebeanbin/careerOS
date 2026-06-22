package com.careeros.domain.job.event;

public record JobCollectionFailedEvent(String runId, String source, String reason) {}

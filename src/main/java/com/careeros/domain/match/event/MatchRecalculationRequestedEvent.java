package com.careeros.domain.match.event;

public record MatchRecalculationRequestedEvent(Long userId, String jobId, String reason) {}

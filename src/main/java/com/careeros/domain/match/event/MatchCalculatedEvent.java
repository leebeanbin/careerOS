package com.careeros.domain.match.event;

public record MatchCalculatedEvent(String matchId, Long userId, double score, double previousScore) {}

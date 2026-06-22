package com.careeros.domain.match.event;

public record StrongMatchFoundEvent(Long userId, String matchId, double score) {}

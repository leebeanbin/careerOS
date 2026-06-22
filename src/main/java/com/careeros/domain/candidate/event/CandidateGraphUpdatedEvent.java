package com.careeros.domain.candidate.event;

public record CandidateGraphUpdatedEvent(Long userId, String graphId, int version) {}

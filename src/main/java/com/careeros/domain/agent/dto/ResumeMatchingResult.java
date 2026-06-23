package com.careeros.domain.agent.dto;

import java.util.List;

public record ResumeMatchingResult(
        Long userId,
        List<ScoredJob> scoredJobs,
        String narrative
) {}

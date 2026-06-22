package com.careeros.domain.agent.dto;

import com.careeros.domain.digest.step.ScoreJobsForAllUsersStep;

import java.util.List;

public record ResumeMatchingResult(
        Long userId,
        List<ScoreJobsForAllUsersStep.ScoredJob> scoredJobs,
        String narrative
) {}

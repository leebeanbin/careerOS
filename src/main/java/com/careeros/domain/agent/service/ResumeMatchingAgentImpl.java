package com.careeros.domain.agent.service;

import com.careeros.domain.agent.dto.ResumeMatchingResult;
import com.careeros.domain.digest.step.ScoreJobsForAllUsersStep;
import com.careeros.global.ai.harness.AgentContext;
import com.careeros.global.ai.harness.AgentIntent;
import com.careeros.global.ai.harness.HarnessEngine;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ResumeMatchingAgentImpl implements ResumeMatchingAgent {

    private final HarnessEngine harnessEngine;

    @Override
    public ResumeMatchingResult match(Long userId) {
        AgentContext result = harnessEngine.execute(AgentIntent.RESUME_MATCHING, userId);
        List<ScoreJobsForAllUsersStep.ScoredJob> scoredJobs = result.get("scoredJobs");
        String narrative = result.get("narrative");
        return new ResumeMatchingResult(userId, scoredJobs, narrative);
    }
}

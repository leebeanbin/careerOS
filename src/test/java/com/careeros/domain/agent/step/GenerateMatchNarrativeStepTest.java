package com.careeros.domain.agent.step;

import com.careeros.domain.agent.dto.ScoredJob;
import com.careeros.domain.candidate.entity.CandidateGraph;
import com.careeros.domain.candidate.entity.CandidateSkill;
import com.careeros.domain.job.entity.*;
import com.careeros.global.ai.AiCallException;
import com.careeros.global.ai.AiFailureType;
import com.careeros.global.ai.harness.AgentContext;
import com.careeros.global.ai.harness.AgentIntent;
import com.careeros.global.ai.harness.tool.GenerateNarrativeTool;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.careeros.domain.candidate.entity.EvidenceSet;
import com.careeros.domain.candidate.entity.EvidenceStrength;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GenerateMatchNarrativeStepTest {

    @Mock GenerateNarrativeTool generateNarrativeTool;
    @InjectMocks GenerateMatchNarrativeStep step;

    @Test
    void execute_withScoredJobs_returnsNarrativeFromTool() {
        when(generateNarrativeTool.invoke(any())).thenReturn("Java 백엔드 포지션에 적합합니다.");

        AgentContext result = step.execute(baseCtx(List.of(scoredJob("job-1"))));

        assertThat((String) result.get("narrative")).isEqualTo("Java 백엔드 포지션에 적합합니다.");
    }

    @Test
    void execute_emptyScoredJobs_returnsDefaultMessage() {
        AgentContext result = step.execute(baseCtx(List.of()));

        assertThat((String) result.get("narrative")).contains("없습니다");
    }

    @Test
    void execute_aiCallFails_returnsFallbackNarrative() {
        when(generateNarrativeTool.invoke(any())).thenThrow(new AiCallException(AiFailureType.TIMEOUT, "narrative", "timeout"));

        AgentContext result = step.execute(baseCtx(List.of(scoredJob("job-1"))));

        assertThat((String) result.get("narrative")).contains("생성하지 못했습니다");
    }

    // Regression: must use domain.agent.dto.ScoredJob, not digest.step.ScoreJobsForAllUsersStep.ScoredJob
    @Test
    void execute_readsScoredJobsAsAgentDto_notDigestDto() {
        when(generateNarrativeTool.invoke(any())).thenReturn("ok");
        ScoredJob agentScoredJob = scoredJob("agent-job");
        AgentContext ctx = baseCtx(List.of(agentScoredJob));

        // Would throw ClassCastException before fix if wrong type was stored
        AgentContext result = step.execute(ctx);

        assertThat(result.has("narrative")).isTrue();
    }

    private AgentContext baseCtx(List<ScoredJob> scoredJobs) {
        CandidateGraph graph = CandidateGraph.empty(1L);
        graph.applyAnalysis(
                List.of(CandidateSkill.of("Java", 0.9, EvidenceStrength.STRONG, EvidenceSet.of(List.of()))),
                List.of(), List.of(), "백엔드"
        );
        return AgentContext.of(AgentIntent.RESUME_MATCHING, 1L)
                .with("scoredJobs", scoredJobs)
                .with("candidateGraph", graph);
    }

    private ScoredJob scoredJob(String rawId) {
        Job job = Job.create(rawId, JobSource.GREENHOUSE, rawId,
                "http://source/" + rawId, "http://apply/" + rawId,
                "Engineer", "Company", "Java 백엔드 개발자를 모집합니다.",
                RoleCategory.BACKEND_ENGINEER, "KR",
                RemoteType.REMOTE, EmploymentType.FULL_TIME,
                ExperienceLevel.MID, List.of(), List.of());
        return new ScoredJob(job, 90.0);
    }
}

package com.careeros.domain.agent.step;

import com.careeros.domain.candidate.entity.CandidateGraph;
import com.careeros.domain.candidate.entity.CandidateSkill;
import com.careeros.domain.digest.step.ScoreJobsForAllUsersStep;
import com.careeros.global.ai.AiCallException;
import com.careeros.global.ai.harness.AgentContext;
import com.careeros.global.ai.harness.AgentStep;
import com.careeros.global.ai.harness.tool.GenerateNarrativeTool;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
@Slf4j
public class GenerateMatchNarrativeStep implements AgentStep {

    private final GenerateNarrativeTool generateNarrativeTool;

    @Override
    public String name() {
        return "agent.generateMatchNarrative";
    }

    @Override
    public AgentContext execute(AgentContext ctx) {
        List<ScoreJobsForAllUsersStep.ScoredJob> scoredJobs = ctx.get("scoredJobs");
        CandidateGraph graph = ctx.get("candidateGraph");

        if (scoredJobs == null || scoredJobs.isEmpty()) {
            return ctx.with("narrative", "매칭된 공고가 없습니다.");
        }

        String candidateSummary = buildCandidateSummary(graph);
        String topJobDesc = scoredJobs.get(0).job().getDescription();

        try {
            String narrative = generateNarrativeTool.invoke(
                    new GenerateNarrativeTool.Input(candidateSummary, topJobDesc));
            return ctx.with("narrative", narrative);
        } catch (AiCallException e) {
            log.warn("[agent] narrative generation failed for userId={}, using fallback: {}",
                    ctx.userId(), e.getMessage());
            return ctx.with("narrative", "AI 매칭 설명을 생성하지 못했습니다. 점수 기반 순위를 참고하세요.");
        }
    }

    private String buildCandidateSummary(CandidateGraph graph) {
        String skills = graph.getSkills().stream()
                .map(CandidateSkill::getSkillName)
                .collect(Collectors.joining(", "));
        String role = graph.getPrimaryRoleCategory() != null ? graph.getPrimaryRoleCategory() : "개발자";
        return role + " 지망. 보유 기술: " + skills;
    }
}

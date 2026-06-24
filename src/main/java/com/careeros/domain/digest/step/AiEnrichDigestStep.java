package com.careeros.domain.digest.step;

import com.careeros.domain.candidate.entity.CandidateGraph;
import com.careeros.domain.candidate.repository.CandidateGraphRepository;
import com.careeros.global.ai.harness.AgentContext;
import com.careeros.global.ai.harness.AgentStep;
import com.careeros.global.ai.harness.tool.GenerateNarrativeTool;
import com.careeros.global.outbound.dto.DinoJobDigestPayload;
import com.careeros.global.outbound.dto.JobCardDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
@Slf4j
public class AiEnrichDigestStep implements AgentStep {

    private final CandidateGraphRepository candidateGraphRepository;
    private final GenerateNarrativeTool generateNarrativeTool;

    @Override
    public String name() {
        return "digest.ai-enrich";
    }

    @Override
    @SuppressWarnings("unchecked")
    public AgentContext execute(AgentContext ctx) {
        Map<Long, List<ScoreJobsForAllUsersStep.ScoredJob>> dedupedScores = ctx.get("dedupedScores");
        DinoJobDigestPayload payload = ctx.get("digestPayload");

        if (payload == null || payload.sections().isEmpty() || dedupedScores == null) {
            return ctx;
        }

        List<DinoJobDigestPayload.UserDigestSection> enriched = payload.sections().stream()
                .map(section -> enrichSection(section, dedupedScores.get(section.userId())))
                .collect(Collectors.toList());

        return ctx.with("digestPayload", new DinoJobDigestPayload(payload.digestDate(), enriched));
    }

    private DinoJobDigestPayload.UserDigestSection enrichSection(
            DinoJobDigestPayload.UserDigestSection section,
            List<ScoreJobsForAllUsersStep.ScoredJob> scoredJobs) {

        if (scoredJobs == null || scoredJobs.isEmpty()) {
            return section;
        }

        Map<String, ScoreJobsForAllUsersStep.ScoredJob> byJobId = scoredJobs.stream()
                .collect(Collectors.toMap(sj -> sj.job().getId(), sj -> sj));

        CandidateGraph graph = candidateGraphRepository.findByUserId(section.userId()).orElse(null);
        String candidateSummary = buildSummary(graph);

        List<JobCardDto> enrichedCards = section.topJobs().stream()
                .map(card -> enrichCard(card, byJobId.get(card.jobId()), candidateSummary))
                .collect(Collectors.toList());

        return new DinoJobDigestPayload.UserDigestSection(section.userId(), enrichedCards);
    }

    private JobCardDto enrichCard(JobCardDto card, ScoreJobsForAllUsersStep.ScoredJob scoredJob, String candidateSummary) {
        if (scoredJob == null || scoredJob.job().getDescription() == null) {
            return card;
        }
        try {
            String narrative = generateNarrativeTool.invoke(
                    new GenerateNarrativeTool.Input(candidateSummary, scoredJob.job().getDescription()));
            return card.withNarrative(narrative);
        } catch (Exception e) {
            log.warn("[digest] narrative generation failed for job={}: {}", card.jobId(), e.getMessage());
            return card;
        }
    }

    private String buildSummary(CandidateGraph graph) {
        if (graph == null || graph.getSkills() == null || graph.getSkills().isEmpty()) {
            return "Experienced software engineer";
        }
        String role = graph.getPrimaryRoleCategory() != null ? graph.getPrimaryRoleCategory() : "Software Engineer";
        String skills = graph.getSkills().stream()
                .map(s -> s.getSkillName())
                .limit(10)
                .collect(Collectors.joining(", "));
        return "Role: " + role + ". Skills: " + skills;
    }
}

package com.careeros.domain.agent.step;

import com.careeros.domain.agent.dto.ScoredJob;
import com.careeros.domain.candidate.entity.CandidateGraph;
import com.careeros.domain.job.entity.Job;
import com.careeros.domain.job.entity.JobSkill;
import com.careeros.global.ai.harness.AgentContext;
import com.careeros.global.ai.harness.AgentStep;
import com.careeros.global.outbound.NotificationChannelRouter;
import com.careeros.global.outbound.dto.MatchAlertPayload;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
@Slf4j
public class DiscordNotifyStep implements AgentStep {

    private static final double STRONG_MATCH_THRESHOLD = 70.0;

    private final NotificationChannelRouter notificationChannelRouter;

    @Override
    public String name() {
        return "agent.discordNotify";
    }

    @Override
    public AgentContext execute(AgentContext ctx) {
        List<ScoredJob> scoredJobs = ctx.get("scoredJobs");
        if (scoredJobs == null || scoredJobs.isEmpty()) {
            return ctx;
        }

        ScoredJob top = scoredJobs.get(0);
        if (top.score() < STRONG_MATCH_THRESHOLD) {
            log.info("[agent] top score={} below threshold, skipping match-alert for userId={}", top.score(), ctx.userId());
            return ctx;
        }

        Job job = top.job();
        CandidateGraph graph = ctx.get("candidateGraph");
        String narrative = ctx.has("narrative") ? ctx.get("narrative") : null;

        Set<String> candidateSkills = graph == null || graph.getSkills() == null ? Set.of() :
                graph.getSkills().stream()
                        .map(s -> s.getSkillName().toLowerCase())
                        .collect(Collectors.toSet());

        List<String> matched = List.of();
        List<String> missing = List.of();
        if (job.getRequiredSkills() != null) {
            matched = job.getRequiredSkills().stream()
                    .filter(s -> candidateSkills.contains(s.getSkillName().toLowerCase()))
                    .map(JobSkill::getSkillName)
                    .collect(Collectors.toList());
            missing = job.getRequiredSkills().stream()
                    .filter(s -> !candidateSkills.contains(s.getSkillName().toLowerCase()))
                    .map(JobSkill::getSkillName)
                    .collect(Collectors.toList());
        }

        MatchAlertPayload alert = new MatchAlertPayload(
                ctx.userId(), job.getId(), job.getTitle(), job.getCompanyName(),
                top.score(), matched, missing, narrative, job.getApplyUrl());

        notificationChannelRouter.sendMatchAlert(alert);
        log.info("[agent] match-alert sent for userId={} jobId={} score={}", ctx.userId(), job.getId(), top.score());
        return ctx;
    }
}

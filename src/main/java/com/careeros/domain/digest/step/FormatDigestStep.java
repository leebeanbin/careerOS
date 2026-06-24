package com.careeros.domain.digest.step;

import com.careeros.domain.candidate.entity.CandidateSkill;
import com.careeros.domain.candidate.entity.CandidateGraph;
import com.careeros.domain.candidate.repository.CandidateGraphRepository;
import com.careeros.domain.job.entity.Job;
import com.careeros.domain.job.entity.JobSkill;
import com.careeros.global.ai.harness.AgentContext;
import com.careeros.global.ai.harness.AgentStep;
import com.careeros.global.outbound.dto.DinoJobDigestPayload;
import com.careeros.global.outbound.dto.JobCardDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
@Slf4j
public class FormatDigestStep implements AgentStep {

    private final CandidateGraphRepository candidateGraphRepository;

    @Override
    public String name() {
        return "digest.format";
    }

    @Override
    @SuppressWarnings("unchecked")
    public AgentContext execute(AgentContext ctx) {
        Map<Long, List<ScoreJobsForAllUsersStep.ScoredJob>> dedupedScores = ctx.get("dedupedScores");
        if (dedupedScores == null || dedupedScores.isEmpty()) {
            return ctx.with("digestPayload", new DinoJobDigestPayload(LocalDate.now().toString(), List.of()));
        }

        List<DinoJobDigestPayload.UserDigestSection> sections = new ArrayList<>();
        for (Map.Entry<Long, List<ScoreJobsForAllUsersStep.ScoredJob>> entry : dedupedScores.entrySet()) {
            Long userId = entry.getKey();
            CandidateGraph graph = candidateGraphRepository.findByUserId(userId).orElse(null);
            Set<String> candidateSkills = graph == null ? Set.of() :
                    graph.getSkills().stream()
                            .map(s -> s.getSkillName().toLowerCase())
                            .collect(Collectors.toSet());

            List<JobCardDto> cards = entry.getValue().stream()
                    .map(sj -> toCard(sj, candidateSkills))
                    .collect(Collectors.toList());

            sections.add(new DinoJobDigestPayload.UserDigestSection(userId, cards));
        }

        DinoJobDigestPayload payload = new DinoJobDigestPayload(LocalDate.now().toString(), sections);
        log.info("[digest] formatted payload for {} sections", sections.size());
        return ctx.with("digestPayload", payload);
    }

    private JobCardDto toCard(ScoreJobsForAllUsersStep.ScoredJob sj, Set<String> candidateSkills) {
        Job job = sj.job();
        List<String> matched = new ArrayList<>();
        List<String> missing = new ArrayList<>();

        if (job.getRequiredSkills() != null) {
            for (JobSkill skill : job.getRequiredSkills()) {
                if (candidateSkills.contains(skill.getSkillName().toLowerCase())) {
                    matched.add(skill.getSkillName());
                } else {
                    missing.add(skill.getSkillName());
                }
            }
        }

        return new JobCardDto(job.getId(), job.getTitle(), job.getCompanyName(),
                job.getApplyUrl(), sj.score(), matched, missing, null);
    }
}

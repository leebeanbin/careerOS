package com.careeros.domain.digest.step;

import com.careeros.domain.digest.repository.JobDigestRecordRepository;
import com.careeros.global.ai.harness.AgentContext;
import com.careeros.global.ai.harness.AgentStep;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
@Slf4j
public class DeduplicateDigestStep implements AgentStep {

    private final JobDigestRecordRepository jobDigestRecordRepository;

    @Override
    public String name() {
        return "digest.deduplicate";
    }

    @Override
    @SuppressWarnings("unchecked")
    public AgentContext execute(AgentContext ctx) {
        Map<Long, List<ScoreJobsForAllUsersStep.ScoredJob>> scoresByUser = ctx.get("scoresByUser");
        if (scoresByUser == null || scoresByUser.isEmpty()) {
            return ctx.with("dedupedScores", Map.of());
        }

        LocalDate today = LocalDate.now();
        Set<String> allJobIds = scoresByUser.values().stream()
                .flatMap(List::stream).map(sj -> sj.job().getId())
                .collect(Collectors.toSet());
        Set<String> alreadySent = jobDigestRecordRepository.findSentJobIds(allJobIds, today);

        Map<Long, List<ScoreJobsForAllUsersStep.ScoredJob>> deduped = new LinkedHashMap<>();
        for (Map.Entry<Long, List<ScoreJobsForAllUsersStep.ScoredJob>> entry : scoresByUser.entrySet()) {
            List<ScoreJobsForAllUsersStep.ScoredJob> filtered = entry.getValue().stream()
                    .filter(sj -> !alreadySent.contains(sj.job().getId()))
                    .collect(Collectors.toList());
            if (!filtered.isEmpty()) {
                deduped.put(entry.getKey(), filtered);
            }
        }

        log.info("[digest] deduplicated: {} users have new jobs to send", deduped.size());
        return ctx.with("dedupedScores", deduped);
    }
}

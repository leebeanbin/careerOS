package com.careeros.global.ai.harness;

import com.careeros.domain.candidate.entity.CandidateGraph;
import com.careeros.domain.candidate.entity.CandidatePreference;
import com.careeros.domain.candidate.repository.CandidateGraphRepository;
import com.careeros.domain.candidate.repository.CandidatePreferenceRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

@Component
@Primary
@RequiredArgsConstructor
@Slf4j
public class DefaultAgentContextBuilder implements AgentContextBuilder {

    private final CandidateGraphRepository candidateGraphRepository;
    private final CandidatePreferenceRepository candidatePreferenceRepository;

    @Override
    public AgentContext build(AgentIntent intent, Long userId) {
        AgentContext ctx = AgentContext.of(intent, userId);

        if (intent == AgentIntent.RESUME_MATCHING && userId != null) {
            CandidateGraph graph = candidateGraphRepository.findByUserId(userId).orElse(null);
            if (graph != null) {
                ctx = ctx.with("candidateGraph", graph);
            }
            CandidatePreference preference = candidatePreferenceRepository.findByUserId(userId).orElse(null);
            if (preference != null) {
                ctx = ctx.with("candidatePreference", preference);
            }
        }

        log.debug("[harness] context built intent={} userId={} keys={}", intent, userId, ctx.data().keySet());
        return ctx;
    }
}

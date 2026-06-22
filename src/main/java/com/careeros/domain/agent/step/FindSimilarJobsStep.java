package com.careeros.domain.agent.step;

import com.careeros.domain.candidate.entity.CandidateGraph;
import com.careeros.domain.candidate.entity.CandidateSkill;
import com.careeros.domain.job.entity.Job;
import com.careeros.domain.job.repository.JobRepository;
import com.careeros.global.ai.EmbeddingClient;
import com.careeros.global.ai.harness.AgentContext;
import com.careeros.global.ai.harness.AgentStep;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

@Component
@Slf4j
public class FindSimilarJobsStep implements AgentStep {

    private static final int CANDIDATE_LIMIT = 30;

    private final EmbeddingClient embeddingClient;
    private final JobRepository jobRepository;

    @Autowired
    public FindSimilarJobsStep(@Lazy EmbeddingClient embeddingClient, JobRepository jobRepository) {
        this.embeddingClient = embeddingClient;
        this.jobRepository = jobRepository;
    }

    @Override
    public String name() {
        return "agent.findSimilarJobs";
    }

    @Override
    public AgentContext execute(AgentContext ctx) {
        CandidateGraph graph = ctx.get("candidateGraph");
        String profileText = buildSkillText(graph);
        List<Double> embedding = embeddingClient.embed(profileText);
        List<Job> jobs = jobRepository.findSimilarJobs(embedding, null, CANDIDATE_LIMIT);
        log.info("[agent] found {} similar jobs for userId={}", jobs.size(), ctx.userId());
        return ctx.with("candidateJobs", jobs);
    }

    private String buildSkillText(CandidateGraph graph) {
        String skills = graph.getSkills().stream()
                .map(CandidateSkill::getSkillName)
                .collect(Collectors.joining(", "));
        String role = graph.getPrimaryRoleCategory() != null ? graph.getPrimaryRoleCategory() : "";
        return role + " " + skills;
    }
}

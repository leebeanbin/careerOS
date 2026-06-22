package com.careeros.domain.job.service;

import com.careeros.domain.job.entity.Job;
import com.careeros.domain.job.repository.JobRepository;
import com.careeros.global.ai.AiCallException;
import com.careeros.global.ai.EmbeddingClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class JobEmbeddingServiceImpl implements JobEmbeddingService {

    private final JobRepository jobRepository;
    private final EmbeddingClient embeddingClient;

    @Override
    public void generateAndStore(String jobId) {
        Job job = jobRepository.findById(jobId).orElse(null);
        if (job == null) {
            log.warn("generateAndStore: job not found jobId={}", jobId);
            return;
        }
        try {
            String input = buildEmbeddingInput(job);
            List<Double> embedding = embeddingClient.embed(input);
            job.updateEmbedding(embedding);
            jobRepository.save(job);
            log.debug("Embedding stored: jobId={} dims={}", jobId, embedding.size());
        } catch (AiCallException e) {
            log.warn("Embedding generation failed: jobId={} reason={}", jobId, e.getMessage());
        } catch (Exception e) {
            log.error("Unexpected error generating embedding: jobId={}", jobId, e);
        }
    }

    @Override
    public List<Job> findSimilar(String jobId, int limit) {
        Job job = jobRepository.findById(jobId).orElse(null);
        if (job == null || !job.hasEmbedding()) {
            return List.of();
        }
        return jobRepository.findSimilarJobs(job.getEmbedding(), jobId, limit);
    }

    private String buildEmbeddingInput(Job job) {
        StringBuilder sb = new StringBuilder();
        sb.append(job.getTitle());
        if (job.getCompanyName() != null) sb.append(" at ").append(job.getCompanyName());
        if (job.getRoleCategory() != null) sb.append(" ").append(job.getRoleCategory().name());
        if (!job.getRequiredSkills().isEmpty()) {
            sb.append(" Skills: ");
            job.getRequiredSkills().forEach(s -> sb.append(s.getSkillName()).append(" "));
        }
        if (job.getDescription() != null && !job.getDescription().isBlank()) {
            String desc = job.getDescription();
            sb.append(" ").append(desc.length() > 1000 ? desc.substring(0, 1000) : desc);
        }
        return sb.toString().strip();
    }
}

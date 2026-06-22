package com.careeros.global.ai.harness.tool;

import com.careeros.domain.job.entity.Job;
import com.careeros.domain.job.service.JobEmbeddingService;
import com.careeros.global.ai.harness.AgentTool;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class FindSimilarJobsTool implements AgentTool<FindSimilarJobsTool.Input, List<Job>> {

    private final JobEmbeddingService jobEmbeddingService;

    public record Input(String jobId, int limit) {}

    @Override
    public String name() {
        return "job.findSimilar";
    }

    @Override
    public List<Job> invoke(Input input) {
        return jobEmbeddingService.findSimilar(input.jobId(), input.limit());
    }
}

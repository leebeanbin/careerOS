package com.careeros.global.ai.harness.tool;

import com.careeros.domain.job.entity.Job;
import com.careeros.domain.job.repository.JobRepository;
import com.careeros.global.ai.harness.AgentTool;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

@Component
@RequiredArgsConstructor
public class FindJobsSince24hTool implements AgentTool<Void, List<Job>> {

    private final JobRepository jobRepository;

    @Override
    public String name() {
        return "job.findSince24h";
    }

    @Override
    public List<Job> invoke(Void input) {
        return jobRepository.findActiveCreatedSince(LocalDateTime.now().minusHours(24));
    }
}

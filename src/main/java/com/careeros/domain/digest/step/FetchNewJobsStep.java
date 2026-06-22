package com.careeros.domain.digest.step;

import com.careeros.domain.job.entity.Job;
import com.careeros.global.ai.harness.AgentContext;
import com.careeros.global.ai.harness.AgentStep;
import com.careeros.global.ai.harness.tool.FindJobsSince24hTool;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class FetchNewJobsStep implements AgentStep {

    private final FindJobsSince24hTool findJobsSince24hTool;

    @Override
    public String name() {
        return "digest.fetchNewJobs";
    }

    @Override
    public AgentContext execute(AgentContext ctx) {
        List<Job> jobs = findJobsSince24hTool.invoke(null);
        log.info("[digest] fetched {} new jobs in last 24h", jobs.size());
        return ctx.with("newJobs", jobs);
    }
}

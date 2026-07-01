package com.careeros.domain.digest.step;

import com.careeros.domain.digest.dto.JobCardDto;
import com.careeros.domain.digest.dto.JobDigestPayload;
import com.careeros.domain.digest.entity.JobDigestRecord;
import com.careeros.domain.digest.repository.JobDigestRecordRepository;
import com.careeros.global.ai.harness.AgentContext;
import com.careeros.global.ai.harness.AgentStep;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

@Component
@RequiredArgsConstructor
@Slf4j
public class PostToWebhookStep implements AgentStep {

    private final JobDigestRecordRepository jobDigestRecordRepository;

    @Override
    public String name() {
        return "digest.postToWebhook";
    }

    @Override
    public AgentContext execute(AgentContext ctx) {
        JobDigestPayload payload = ctx.get("digestPayload");
        if (payload == null || payload.sections().isEmpty()) {
            log.info("[digest] no payload to record");
            return ctx;
        }

        LocalDate today = LocalDate.now();
        for (JobDigestPayload.UserDigestSection section : payload.sections()) {
            for (JobCardDto card : section.topJobs()) {
                jobDigestRecordRepository.save(JobDigestRecord.of(card.jobId(), today));
            }
        }

        log.info("[digest] recorded digest for date={}", today);
        return ctx;
    }
}

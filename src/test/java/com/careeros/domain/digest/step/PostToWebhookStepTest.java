package com.careeros.domain.digest.step;

import com.careeros.domain.digest.dto.JobCardDto;
import com.careeros.domain.digest.dto.JobDigestPayload;
import com.careeros.domain.digest.repository.JobDigestRecordRepository;
import com.careeros.global.ai.harness.AgentContext;
import com.careeros.global.ai.harness.AgentIntent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PostToWebhookStepTest {

    @Mock JobDigestRecordRepository jobDigestRecordRepository;
    @InjectMocks PostToWebhookStep step;

    @Test
    void execute_emptyPayload_skipsAll() {
        JobDigestPayload empty = new JobDigestPayload("2026-06-25", List.of());
        AgentContext ctx = AgentContext.of(AgentIntent.DAILY_DIGEST, null).with("digestPayload", empty);

        step.execute(ctx);

        verifyNoInteractions(jobDigestRecordRepository);
    }

    @Test
    void execute_nullPayload_skipsAll() {
        AgentContext ctx = AgentContext.of(AgentIntent.DAILY_DIGEST, null);

        step.execute(ctx);

        verifyNoInteractions(jobDigestRecordRepository);
    }

    @Test
    void execute_success_savesRecords() {
        JobCardDto card = new JobCardDto("job-1", "Eng", "Acme", null, 80.0, List.of(), List.of(), null);
        JobDigestPayload payload = new JobDigestPayload("2026-06-25",
                List.of(new JobDigestPayload.UserDigestSection(1L, List.of(card))));
        AgentContext ctx = AgentContext.of(AgentIntent.DAILY_DIGEST, null).with("digestPayload", payload);

        step.execute(ctx);

        verify(jobDigestRecordRepository).save(any());
    }
}

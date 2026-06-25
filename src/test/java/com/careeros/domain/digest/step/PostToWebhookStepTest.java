package com.careeros.domain.digest.step;

import com.careeros.domain.digest.repository.JobDigestRecordRepository;
import com.careeros.global.ai.harness.AgentContext;
import com.careeros.global.ai.harness.AgentIntent;
import com.careeros.global.outbound.NotificationChannelRouter;
import com.careeros.global.outbound.dto.DinoJobDigestPayload;
import com.careeros.global.outbound.dto.JobCardDto;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PostToWebhookStepTest {

    @Mock NotificationChannelRouter channelRouter;
    @Mock JobDigestRecordRepository jobDigestRecordRepository;
    @InjectMocks PostToWebhookStep step;

    @Test
    void execute_emptyPayload_skipsAll() {
        DinoJobDigestPayload empty = new DinoJobDigestPayload("2026-06-25", List.of());
        AgentContext ctx = AgentContext.of(AgentIntent.DAILY_DIGEST, null).with("digestPayload", empty);

        step.execute(ctx);

        verifyNoInteractions(channelRouter);
        verifyNoInteractions(jobDigestRecordRepository);
    }

    @Test
    void execute_nullPayload_skipsAll() {
        AgentContext ctx = AgentContext.of(AgentIntent.DAILY_DIGEST, null);

        step.execute(ctx);

        verifyNoInteractions(channelRouter);
        verifyNoInteractions(jobDigestRecordRepository);
    }

    @Test
    void execute_success_sendsAndSavesRecords() {
        JobCardDto card = new JobCardDto("job-1", "Eng", "Acme", null, 80.0, List.of(), List.of(), null);
        DinoJobDigestPayload payload = new DinoJobDigestPayload("2026-06-25",
                List.of(new DinoJobDigestPayload.UserDigestSection(1L, List.of(card))));
        AgentContext ctx = AgentContext.of(AgentIntent.DAILY_DIGEST, null).with("digestPayload", payload);

        step.execute(ctx);

        verify(channelRouter).send(payload);
        verify(jobDigestRecordRepository).save(any());
    }

    @Test
    void execute_sendFails_recordNotSaved() {
        JobCardDto card = new JobCardDto("job-1", "Eng", "Acme", null, 80.0, List.of(), List.of(), null);
        DinoJobDigestPayload payload = new DinoJobDigestPayload("2026-06-25",
                List.of(new DinoJobDigestPayload.UserDigestSection(1L, List.of(card))));
        AgentContext ctx = AgentContext.of(AgentIntent.DAILY_DIGEST, null).with("digestPayload", payload);
        doThrow(new RuntimeException("webhook down")).when(channelRouter).send(any());

        try {
            step.execute(ctx);
        } catch (RuntimeException ignored) {}

        verifyNoInteractions(jobDigestRecordRepository);
    }
}

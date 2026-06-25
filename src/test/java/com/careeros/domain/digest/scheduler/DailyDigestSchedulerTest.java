package com.careeros.domain.digest.scheduler;

import com.careeros.domain.digest.service.DailyDigestAgent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DailyDigestSchedulerTest {

    @Mock DailyDigestAgent dailyDigestAgent;
    @InjectMocks DailyDigestScheduler scheduler;

    @Test
    void runDailyDigest_delegatesToAgent() {
        scheduler.runDailyDigest();

        verify(dailyDigestAgent).runDailyDigest();
    }

    @Test
    void runDailyDigest_agentThrows_doesNotPropagate() {
        doThrow(new RuntimeException("harness error")).when(dailyDigestAgent).runDailyDigest();

        scheduler.runDailyDigest();
        // no exception thrown
    }
}

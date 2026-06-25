package com.careeros.domain.collector.scheduler;

import com.careeros.domain.collector.service.JobCollectionService;
import com.careeros.domain.job.entity.JobSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class JobCollectionSchedulerTest {

    @Mock JobCollectionService jobCollectionService;
    @InjectMocks JobCollectionScheduler scheduler;

    @Test
    void collectGreenhouse_delegatesToService() {
        scheduler.collectGreenhouse();
        verify(jobCollectionService).runCollection(List.of(JobSource.GREENHOUSE), false);
    }

    @Test
    void collectLever_delegatesToService() {
        scheduler.collectLever();
        verify(jobCollectionService).runCollection(List.of(JobSource.LEVER), false);
    }

    @Test
    void collectAshby_delegatesToService() {
        scheduler.collectAshby();
        verify(jobCollectionService).runCollection(List.of(JobSource.ASHBY), false);
    }

    @Test
    void collectSaramin_delegatesToService() {
        scheduler.collectSaramin();
        verify(jobCollectionService).runCollection(List.of(JobSource.SARAMIN), false);
    }

    @Test
    void collectRemoteOk_delegatesToService() {
        scheduler.collectRemoteOk();
        verify(jobCollectionService).runCollection(List.of(JobSource.REMOTEOK), false);
    }
}

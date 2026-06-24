package com.careeros.domain.collector.service;

import com.careeros.domain.collector.dto.CollectionResult;
import com.careeros.domain.collector.dto.CollectorDto;
import com.careeros.domain.collector.dto.RawJobPayload;
import com.careeros.domain.collector.entity.CollectionRun;
import com.careeros.domain.collector.entity.JobSourceConfig;
import com.careeros.domain.collector.repository.CollectionRunRepository;
import com.careeros.domain.collector.repository.JobSourceConfigRepository;
import com.careeros.domain.job.entity.JobSource;
import com.careeros.domain.job.entity.RawJob;
import com.careeros.domain.job.repository.RawJobRepository;
import com.careeros.global.lock.LockManager;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class JobCollectionServiceTest {

    @Mock JobSourceConfigRepository sourceConfigRepository;
    @Mock CollectionRunRepository collectionRunRepository;
    @Mock RawJobRepository rawJobRepository;
    @Mock ApplicationEventPublisher eventPublisher;
    @Mock MeterRegistry meterRegistry;
    @Mock LockManager lockManager;
    @Mock JobCollector greenhouse;
    @Mock JobCollector lever;

    JobCollectionServiceImpl service;

    final JobSourceConfig ghConfig = JobSourceConfig.of(JobSource.GREENHOUSE, "Stripe", "stripe", "US");
    final JobSourceConfig lvConfig = JobSourceConfig.of(JobSource.LEVER, "Acme", "acme", "US");

    @BeforeEach
    void setUp() {
        service = new JobCollectionServiceImpl(
                List.of(greenhouse, lever),
                sourceConfigRepository,
                collectionRunRepository,
                rawJobRepository,
                eventPublisher,
                meterRegistry,
                lockManager
        );
        lenient().when(lockManager.acquire(anyString(), anyString(), anyLong(), anyLong())).thenReturn(true);
        ReflectionTestUtils.setField(service, "maxRetries", 3);
        ReflectionTestUtils.setField(service, "retryDelayMs", 0L);  // no sleep in tests

        Counter counter = mock(Counter.class);
        Timer timer = mock(Timer.class);
        lenient().when(meterRegistry.counter(anyString(), any(String[].class))).thenReturn(counter);
        lenient().when(meterRegistry.timer(anyString(), any(String[].class))).thenReturn(timer);
        when(collectionRunRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        lenient().when(rawJobRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    private RawJobPayload payload(String sourceJobId) {
        return new RawJobPayload(
                JobSource.GREENHOUSE, sourceJobId, "Engineer", "Stripe",
                "desc", "US", "https://src", "https://apply",
                "hash-" + sourceJobId, "{}", LocalDateTime.now()
        );
    }

    @Test
    void upsert_newJob_createsAndPublishesEvent() {
        when(greenhouse.supports(ghConfig)).thenReturn(true);
        when(sourceConfigRepository.findAllEnabled()).thenReturn(List.of(ghConfig));
        RawJobPayload p = payload("gh-001");
        when(greenhouse.collect(any(), any())).thenReturn(CollectionResult.of(JobSource.GREENHOUSE, List.of(p), List.of()));
        when(rawJobRepository.findBySourceAndSourceJobId(JobSource.GREENHOUSE, "gh-001"))
                .thenReturn(Optional.empty());

        List<CollectorDto.RunResponse> responses = service.runCollection(null, false);

        assertThat(responses).hasSize(1);
        assertThat(responses.get(0).upsertedCount()).isEqualTo(1);
        verify(rawJobRepository).save(any(RawJob.class));
    }

    @Test
    void upsert_duplicateJob_unchangedContent_skipsUpdate() {
        when(greenhouse.supports(ghConfig)).thenReturn(true);
        when(sourceConfigRepository.findAllEnabled()).thenReturn(List.of(ghConfig));
        RawJobPayload p = payload("gh-002");

        RawJob existing = RawJob.create(JobSource.GREENHOUSE, "gh-002", "Engineer",
                "Stripe", "desc", "US", "https://src", "https://apply", "hash-gh-002", "{}");
        when(greenhouse.collect(any(), any())).thenReturn(CollectionResult.of(JobSource.GREENHOUSE, List.of(p), List.of()));
        when(rawJobRepository.findBySourceAndSourceJobId(JobSource.GREENHOUSE, "gh-002"))
                .thenReturn(Optional.of(existing));

        service.runCollection(null, false);

        verify(rawJobRepository, times(1)).save(existing);
    }

    @Test
    void upsert_duplicateJob_changedContent_updatesAndQueues() {
        when(greenhouse.supports(ghConfig)).thenReturn(true);
        when(sourceConfigRepository.findAllEnabled()).thenReturn(List.of(ghConfig));

        RawJob existing = RawJob.create(JobSource.GREENHOUSE, "gh-003", "Old Title",
                "Stripe", "old desc", "US", "https://src", "https://apply", "old-hash", "{}");
        RawJobPayload p = new RawJobPayload(
                JobSource.GREENHOUSE, "gh-003", "New Title", "Stripe",
                "new desc", "US", "https://src", "https://apply",
                "new-hash", "{}", LocalDateTime.now()
        );
        when(greenhouse.collect(any(), any())).thenReturn(CollectionResult.of(JobSource.GREENHOUSE, List.of(p), List.of()));
        when(rawJobRepository.findBySourceAndSourceJobId(JobSource.GREENHOUSE, "gh-003"))
                .thenReturn(Optional.of(existing));

        service.runCollection(null, false);

        assertThat(existing.getTitle()).isEqualTo("New Title");
        verify(rawJobRepository).save(existing);
    }

    @Test
    void partialSuccess_singlePayloadFails_continuesAndMarksPartial() {
        when(greenhouse.supports(ghConfig)).thenReturn(true);
        when(sourceConfigRepository.findAllEnabled()).thenReturn(List.of(ghConfig));

        RawJobPayload p1 = payload("ok-1");
        RawJobPayload p2 = payload("fail-2");
        when(greenhouse.collect(any(), any())).thenReturn(
                CollectionResult.of(JobSource.GREENHOUSE, List.of(p1, p2), List.of()));
        when(rawJobRepository.findBySourceAndSourceJobId(JobSource.GREENHOUSE, "ok-1"))
                .thenReturn(Optional.empty());
        when(rawJobRepository.findBySourceAndSourceJobId(JobSource.GREENHOUSE, "fail-2"))
                .thenThrow(new RuntimeException("DB error"));

        List<CollectorDto.RunResponse> responses = service.runCollection(null, false);

        assertThat(responses.get(0).upsertedCount()).isEqualTo(1);
        assertThat(responses.get(0).failedCount()).isEqualTo(1);
    }

    @Test
    void ashby_noCollectorSupports_skipGracefully() {
        JobSourceConfig ashbyConfig = JobSourceConfig.of(JobSource.ASHBY, "TechCo", "techco", "US");
        when(sourceConfigRepository.findAllEnabled()).thenReturn(List.of(ashbyConfig));
        when(greenhouse.supports(ashbyConfig)).thenReturn(false);
        when(lever.supports(ashbyConfig)).thenReturn(false);

        List<CollectorDto.RunResponse> responses = service.runCollection(null, false);

        assertThat(responses.get(0).upsertedCount()).isEqualTo(0);
        verify(rawJobRepository, never()).save(any());
    }

    @Test
    void saramin_noCollectorSupports_skipGracefully() {
        JobSourceConfig saraminConfig = JobSourceConfig.of(JobSource.SARAMIN, "Company", null, "KR");
        when(sourceConfigRepository.findAllEnabled()).thenReturn(List.of(saraminConfig));
        when(greenhouse.supports(saraminConfig)).thenReturn(false);
        when(lever.supports(saraminConfig)).thenReturn(false);

        List<CollectorDto.RunResponse> responses = service.runCollection(null, false);

        assertThat(responses.get(0).upsertedCount()).isEqualTo(0);
        verify(rawJobRepository, never()).save(any());
    }

    @Test
    void collect_transientError_retriesAndSucceeds() {
        when(greenhouse.supports(ghConfig)).thenReturn(true);
        when(sourceConfigRepository.findAllEnabled()).thenReturn(List.of(ghConfig));
        RawJobPayload p = payload("gh-retry-1");
        when(rawJobRepository.findBySourceAndSourceJobId(JobSource.GREENHOUSE, "gh-retry-1"))
                .thenReturn(Optional.empty());

        // First 2 attempts throw 503, 3rd succeeds
        when(greenhouse.collect(any(), any()))
                .thenThrow(new HttpServerErrorException(HttpStatus.SERVICE_UNAVAILABLE))
                .thenThrow(new HttpServerErrorException(HttpStatus.SERVICE_UNAVAILABLE))
                .thenReturn(CollectionResult.of(JobSource.GREENHOUSE, List.of(p), List.of()));

        List<CollectorDto.RunResponse> responses = service.runCollection(null, false);

        assertThat(responses.get(0).upsertedCount()).isEqualTo(1);
        verify(greenhouse, times(3)).collect(any(), any());
    }

    @Test
    void collect_allRetriesExhausted_failsRun() {
        when(greenhouse.supports(ghConfig)).thenReturn(true);
        when(sourceConfigRepository.findAllEnabled()).thenReturn(List.of(ghConfig));

        when(greenhouse.collect(any(), any()))
                .thenThrow(new HttpServerErrorException(HttpStatus.SERVICE_UNAVAILABLE));

        List<CollectorDto.RunResponse> responses = service.runCollection(null, false);

        assertThat(responses.get(0).upsertedCount()).isEqualTo(0);
        // maxRetries=3 → 4 total attempts
        verify(greenhouse, times(4)).collect(any(), any());
    }
}

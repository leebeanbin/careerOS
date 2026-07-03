package com.careeros.domain.collector.service;

import com.careeros.global.exception.DomainException;
import com.careeros.global.exception.ErrorCode;
import com.careeros.domain.collector.dto.CollectionResult;
import com.careeros.domain.collector.dto.CollectorDto;
import com.careeros.domain.collector.dto.JobCollectionRequest;
import com.careeros.domain.collector.dto.RawJobPayload;
import com.careeros.domain.collector.entity.CollectionRun;
import com.careeros.domain.collector.entity.JobSourceConfig;
import com.careeros.domain.collector.repository.CollectionRunRepository;
import com.careeros.domain.collector.repository.JobSourceConfigRepository;
import com.careeros.domain.job.entity.JobSource;
import com.careeros.domain.job.entity.RawJob;
import com.careeros.domain.job.event.JobCollectionFailedEvent;
import com.careeros.domain.job.event.JobCollectionStartedEvent;
import com.careeros.domain.job.event.RawJobCollectedEvent;
import com.careeros.domain.job.repository.RawJobRepository;
import com.careeros.global.lock.LockManager;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.HttpServerErrorException;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class JobCollectionServiceImpl implements JobCollectionService {

    private final List<JobCollector> collectors;
    private final JobSourceConfigRepository sourceConfigRepository;
    private final CollectionRunRepository collectionRunRepository;
    private final RawJobRepository rawJobRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final MeterRegistry meterRegistry;
    private final LockManager lockManager;

    @Value("${app.collector.max-retries:3}")
    private int maxRetries;

    @Value("${app.collector.retry-delay-ms:2000}")
    private long retryDelayMs;

    @Override
    public List<CollectorDto.RunResponse> runCollection(List<JobSource> sources, boolean force) {
        List<JobSourceConfig> configs = sources == null || sources.isEmpty()
                ? sourceConfigRepository.findAllEnabled()
                : sources.stream()
                        .flatMap(s -> sourceConfigRepository.findBySourceAndEnabled(s, true).stream())
                        .toList();

        List<CollectorDto.RunResponse> responses = new ArrayList<>();
        for (JobSourceConfig config : configs) {
            responses.add(runForConfig(config, force));
        }
        return responses;
    }

    private CollectorDto.RunResponse runForConfig(JobSourceConfig config, boolean force) {
        String lockKey = "lock:collector:" + config.getSource().name();
        String lockValue = UUID.randomUUID().toString();
        if (!lockManager.acquire(lockKey, lockValue, 3000L, 300000L)) {
            log.warn("Collector already running for source={}, skipping", config.getSource());
            return new CollectorDto.RunResponse(null, config.getSource(), null, 0, 0, 0,
                    List.of("Skipped: already running"), null, null);
        }
        try {
        return runForConfigLocked(config, force);
        } finally {
            lockManager.release(lockKey, lockValue);
        }
    }

    private CollectorDto.RunResponse runForConfigLocked(JobSourceConfig config, boolean force) {
        CollectionRun run = collectionRunRepository.save(CollectionRun.start(config.getSource()));
        eventPublisher.publishEvent(new JobCollectionStartedEvent(run.runId(), config.getSource().name()));
        String source = config.getSource().name();
        Instant startTime = Instant.now();

        try {
            JobCollector collector = collectors.stream()
                    .filter(c -> c.supports(config))
                    .findFirst()
                    .orElse(null);

            if (collector == null) {
                run.fail("No collector supports config: source=" + config.getSource());
                collectionRunRepository.save(run);
                return toResponse(run);
            }

            CollectionResult result = collectWithRetry(collector, config);
            int upserted = 0;
            int failed = 0;
            List<String> warnings = new ArrayList<>(result.warnings());

            for (RawJobPayload payload : result.payloads()) {
                try {
                    RawJob rawJob = upsertRawJob(payload, run.runId());
                    eventPublisher.publishEvent(new RawJobCollectedEvent(rawJob.getId(), payload.source().name()));
                    upserted++;
                } catch (Exception e) {
                    failed++;
                    warnings.add("Upsert failed for sourceJobId=" + payload.sourceJobId() + ": " + e.getMessage());
                    log.warn("Failed to upsert raw job: {}", e.getMessage());
                }
            }

            run.complete(result.successCount(), upserted, failed, warnings);
            collectionRunRepository.save(run);
            recordRunMetrics(source, "success", startTime);

        } catch (Exception e) {
            log.error("Collection run failed for source={}: {}", config.getSource(), e.getMessage(), e);
            run.fail(e.getMessage());
            collectionRunRepository.save(run);
            eventPublisher.publishEvent(new JobCollectionFailedEvent(run.runId(), config.getSource().name(), e.getMessage()));
            recordRunMetrics(source, "failure", startTime);
        }

        return toResponse(run);
    }

    private void recordRunMetrics(String source, String status, Instant startTime) {
        meterRegistry.counter("careeros.collector.run.total", "source", source, "status", status).increment();
        meterRegistry.timer("careeros.collector.run.duration", "source", source)
                .record(Duration.between(startTime, Instant.now()));
    }

    private CollectionResult collectWithRetry(JobCollector collector, JobSourceConfig config) {
        JobCollectionRequest request = JobCollectionRequest.of(config.getSource());
        Exception lastException = null;
        for (int attempt = 0; attempt <= maxRetries; attempt++) {
            try {
                return collector.collect(config, request);
            } catch (ResourceAccessException | HttpServerErrorException e) {
                lastException = e;
                if (attempt < maxRetries) {
                    long delay = retryDelayMs * (long) Math.pow(2, attempt);
                    log.warn("Collector transient error (attempt {}/{}): {} — retrying in {}ms",
                            attempt + 1, maxRetries + 1, e.getMessage(), delay);
                    try { Thread.sleep(delay); } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        throw new RuntimeException(ie);
                    }
                }
            }
        }
        throw new DomainException(ErrorCode.EXTERNAL_API_FAILED,
                "Collector failed after " + (maxRetries + 1) + " attempts: "
                        + (lastException != null ? lastException.getMessage() : "unknown"));
    }

    private RawJob upsertRawJob(RawJobPayload payload, String runId) {
        Optional<RawJob> existing = rawJobRepository.findBySourceAndSourceJobId(
                payload.source(), payload.sourceJobId());

        if (existing.isPresent()) {
            RawJob job = existing.get();
            if (job.isContentChanged(payload.contentHash())) {
                job.updateContent(payload.title(), payload.companyName(),
                        payload.description(), payload.contentHash(), payload.rawPayload());
            }
            return rawJobRepository.save(job);
        }

        return rawJobRepository.save(RawJob.create(
                payload.source(), payload.sourceJobId(),
                payload.title(), payload.companyName(),
                payload.description(), payload.country(),
                payload.sourceUrl(), payload.applyUrl(),
                payload.contentHash(), payload.rawPayload()
        ));
    }

    private CollectorDto.RunResponse toResponse(CollectionRun run) {
        return new CollectorDto.RunResponse(
                run.runId(),
                run.getSource(),
                run.getStatus(),
                run.getCollectedCount(),
                run.getUpsertedCount(),
                run.getFailedCount(),
                run.getWarnings(),
                run.getStartedAt(),
                run.getCompletedAt()
        );
    }
}

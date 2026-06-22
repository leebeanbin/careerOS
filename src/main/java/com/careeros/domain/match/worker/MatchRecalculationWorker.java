package com.careeros.domain.match.worker;

import com.careeros.domain.job.entity.Job;
import com.careeros.domain.job.entity.JobStatus;
import com.careeros.domain.job.repository.JobRepository;
import com.careeros.domain.match.service.MatchService;
import com.careeros.global.common.RedisQueueConsumer;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@ConditionalOnProperty(name = "app.collector.scheduler.enabled", havingValue = "true", matchIfMissing = true)
@RequiredArgsConstructor
@Slf4j
public class MatchRecalculationWorker {

    private final RedisQueueConsumer redisQueueConsumer;
    private final MatchService matchService;
    private final JobRepository jobRepository;
    private final ObjectMapper objectMapper;

    @Value("${app.queue.match-recalculation}")
    private String queueKey;

    @Scheduled(fixedDelay = 1000)
    public void process() {
        String raw = redisQueueConsumer.poll(queueKey);
        if (raw == null) return;

        try {
            Message msg = objectMapper.readValue(raw, Message.class);

            if (msg.jobId() != null) {
                matchService.calculateMatch(msg.userId(), msg.jobId());
            } else {
                List<Job> activeJobs = jobRepository.findByStatus(JobStatus.ACTIVE);
                for (Job job : activeJobs) {
                    try {
                        matchService.calculateMatch(msg.userId(), job.getId());
                    } catch (Exception e) {
                        log.warn("Match recalculation failed for userId={} jobId={}: {}",
                                msg.userId(), job.getId(), e.getMessage());
                    }
                }
            }
            redisQueueConsumer.ack(queueKey, raw);
        } catch (JsonProcessingException e) {
            log.error("Failed to deserialize match recalculation message: {}", raw, e);
            redisQueueConsumer.nack(queueKey, raw);
        } catch (Exception e) {
            log.error("Match recalculation worker error: {}", e.getMessage(), e);
            redisQueueConsumer.nack(queueKey, raw);
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Message(Long userId, String jobId, String reason) {}
}

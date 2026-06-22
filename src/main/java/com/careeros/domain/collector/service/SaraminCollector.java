package com.careeros.domain.collector.service;

import com.careeros.domain.collector.dto.CollectionResult;
import com.careeros.domain.collector.dto.JobCollectionRequest;
import com.careeros.domain.collector.dto.RawJobPayload;
import com.careeros.domain.collector.entity.JobSourceConfig;
import com.careeros.domain.job.entity.JobSource;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class SaraminCollector implements JobCollector {

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;

    @Value("${app.collector.saramin.access-key:}")
    private String accessKey;

    @Value("${app.collector.saramin.api-url:https://oapi.saramin.co.kr/job-search}")
    private String apiUrl;

    @Override
    public JobSource source() { return JobSource.SARAMIN; }

    @Override
    public boolean supports(JobSourceConfig config) {
        return config.getSource() == JobSource.SARAMIN && !accessKey.isBlank();
    }

    @Override
    public CollectionResult collect(JobSourceConfig config, JobCollectionRequest request) {
        if (accessKey.isBlank()) {
            log.info("Saramin access key not configured, skipping collection");
            return CollectionResult.empty(source());
        }

        List<RawJobPayload> payloads = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        int start = 0;
        int pageSize = Math.min(request.pageSize(), 110);

        try {
            while (true) {
                String url = UriComponentsBuilder.fromHttpUrl(apiUrl)
                        .queryParam("access-key", accessKey)
                        .queryParam("job_type", "1")
                        .queryParam("count", pageSize)
                        .queryParam("start", start)
                        .queryParam("fields", "expiration-date,close-type,keyword-code,count")
                        .toUriString();

                String raw = restTemplate.getForObject(url, String.class);
                JsonNode root = objectMapper.readTree(raw);
                JsonNode jobs = root.path("jobs").path("job");

                if (!jobs.isArray() || jobs.size() == 0) break;

                for (JsonNode job : jobs) {
                    try {
                        payloads.add(toPayload(job, config));
                    } catch (Exception e) {
                        warnings.add("Failed to parse Saramin job id="
                                + job.path("id").asText() + ": " + e.getMessage());
                    }
                }

                int total = root.path("jobs").path("total").asInt(0);
                start += jobs.size();
                if (start >= total || start >= 1000) break;
            }
        } catch (Exception e) {
            log.error("Saramin collection failed: {}", e.getMessage());
            if (payloads.isEmpty()) return CollectionResult.empty(source());
        }

        return CollectionResult.of(source(), payloads, warnings);
    }

    private RawJobPayload toPayload(JsonNode job, JobSourceConfig config) throws Exception {
        String sourceJobId = job.path("id").asText();
        String title = job.path("position").path("title").asText();
        String company = job.path("company").path("detail").path("name").asText(config.getCompanyName());
        String url = job.path("url").asText();
        String rawJson = objectMapper.writeValueAsString(job);
        String contentHash = sha256(rawJson);

        return new RawJobPayload(
                source(),
                sourceJobId,
                title,
                company,
                "",
                "KR",
                url,
                url,
                contentHash,
                rawJson,
                LocalDateTime.now()
        );
    }

    private String sha256(String input) throws Exception {
        byte[] digest = MessageDigest.getInstance("SHA-256")
                .digest(input.getBytes(StandardCharsets.UTF_8));
        return Base64.getEncoder().encodeToString(digest);
    }
}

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
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class AshbyCollector implements JobCollector {

    private static final String API_URL = "https://api.ashbyhq.com/jobPosting.list";

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;

    @Value("${app.collector.ashby.api-key:}")
    private String apiKey;

    @Override
    public JobSource source() { return JobSource.ASHBY; }

    @Override
    public boolean supports(JobSourceConfig config) {
        return config.getSource() == JobSource.ASHBY
                && config.getBoardToken() != null
                && !apiKey.isBlank();
    }

    @Override
    public CollectionResult collect(JobSourceConfig config, JobCollectionRequest request) {
        if (apiKey.isBlank()) {
            log.info("Ashby API key not configured, skipping collection");
            return CollectionResult.empty(source());
        }

        List<RawJobPayload> payloads = new ArrayList<>();
        List<String> warnings = new ArrayList<>();

        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.setBasicAuth(apiKey, "");
            String body = "{\"jobBoardHandle\":\"" + config.getBoardToken() + "\"}";

            ResponseEntity<String> response = restTemplate.exchange(
                    API_URL, HttpMethod.POST,
                    new HttpEntity<>(body, headers), String.class);

            JsonNode root = objectMapper.readTree(response.getBody());
            JsonNode jobs = root.path("results");

            for (JsonNode job : jobs) {
                try {
                    payloads.add(toPayload(job, config));
                } catch (Exception e) {
                    warnings.add("Failed to parse Ashby job id=" + job.path("id").asText() + ": " + e.getMessage());
                }
            }
        } catch (Exception e) {
            log.error("Ashby collection failed for board={}: {}", config.getBoardToken(), e.getMessage());
            return CollectionResult.empty(source());
        }

        return CollectionResult.of(source(), payloads, warnings);
    }

    private RawJobPayload toPayload(JsonNode job, JobSourceConfig config) throws Exception {
        String sourceJobId = job.path("id").asText();
        String title = job.path("title").asText();
        String descriptionHtml = job.path("descriptionHtml").asText("");
        String jobUrl = job.path("jobUrl").asText();
        String rawJson = objectMapper.writeValueAsString(job);
        String contentHash = sha256(descriptionHtml);

        return new RawJobPayload(
                source(),
                sourceJobId,
                title,
                config.getCompanyName(),
                descriptionHtml,
                config.getCountryHint(),
                jobUrl,
                jobUrl,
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

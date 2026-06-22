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
import java.util.stream.StreamSupport;

/**
 * Collects remote job postings from RemoteOK (https://remoteok.com).
 * Uses the public JSON API at /api — no key required.
 * First element of the response array is metadata and is skipped.
 * Optional: boardToken on JobSourceConfig can filter by tag (e.g. "java", "spring").
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RemoteOkCollector implements JobCollector {

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;

    @Value("${app.collector.remoteok.api-url:https://remoteok.com/api}")
    private String apiUrl;

    @Override
    public JobSource source() { return JobSource.REMOTEOK; }

    @Override
    public boolean supports(JobSourceConfig config) {
        return config.getSource() == JobSource.REMOTEOK;
    }

    @Override
    public CollectionResult collect(JobSourceConfig config, JobCollectionRequest request) {
        List<RawJobPayload> payloads = new ArrayList<>();
        List<String> warnings = new ArrayList<>();

        try {
            String url = buildUrl(config);

            HttpHeaders headers = new HttpHeaders();
            headers.set("Accept", "application/json");
            headers.set("User-Agent", "CareerOS/1.0 job-aggregator");
            ResponseEntity<String> response = restTemplate.exchange(
                    url, HttpMethod.GET, new HttpEntity<>(headers), String.class);

            JsonNode root = objectMapper.readTree(response.getBody());

            // RemoteOK API: first array element is metadata, rest are job postings
            List<JsonNode> jobs = StreamSupport.stream(root.spliterator(), false)
                    .filter(node -> node.has("id") && node.has("position"))
                    .toList();

            for (JsonNode job : jobs) {
                try {
                    payloads.add(toPayload(job));
                } catch (Exception e) {
                    warnings.add("Failed to parse RemoteOK job id=" + job.path("id").asText() + ": " + e.getMessage());
                }
            }
        } catch (Exception e) {
            log.error("RemoteOK collection failed: {}", e.getMessage());
            return CollectionResult.empty(source());
        }

        return CollectionResult.of(source(), payloads, warnings);
    }

    private String buildUrl(JobSourceConfig config) {
        if (config.getBoardToken() != null && !config.getBoardToken().isBlank()) {
            return apiUrl + "?tags=" + config.getBoardToken();
        }
        return apiUrl;
    }

    private RawJobPayload toPayload(JsonNode job) throws Exception {
        String sourceJobId = job.path("id").asText();
        String title = job.path("position").asText();
        String company = job.path("company").asText("");
        String description = job.path("description").asText("");
        String jobUrl = job.path("url").asText("https://remoteok.com/remote-jobs/" + sourceJobId);
        String applyUrl = job.path("apply_url").asText(jobUrl);
        String rawJson = objectMapper.writeValueAsString(job);
        String contentHash = sha256(rawJson);

        return new RawJobPayload(
                source(),
                sourceJobId,
                title,
                company,
                description,
                "REMOTE",
                jobUrl,
                applyUrl,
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

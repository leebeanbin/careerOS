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

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class LeverCollector implements JobCollector {

    @Value("${app.collector.lever.api-base-url:https://api.lever.co}")
    private String apiBaseUrl;

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;

    @Override
    public JobSource source() { return JobSource.LEVER; }

    @Override
    public boolean supports(JobSourceConfig config) {
        return config.getSource() == JobSource.LEVER && config.getBoardToken() != null;
    }

    @Override
    public CollectionResult collect(JobSourceConfig config, JobCollectionRequest request) {
        List<RawJobPayload> payloads = new ArrayList<>();
        List<String> warnings = new ArrayList<>();

        try {
            String url = apiBaseUrl + "/v0/postings/" + config.getBoardToken() + "?mode=json&limit=250";
            String raw = restTemplate.getForObject(url, String.class);
            JsonNode jobs = objectMapper.readTree(raw);

            for (JsonNode job : jobs) {
                try {
                    payloads.add(toPayload(job, config));
                } catch (Exception e) {
                    warnings.add("Failed to parse job id=" + job.path("id").asText() + ": " + e.getMessage());
                }
            }
        } catch (Exception e) {
            log.error("Lever collection failed for board={}: {}", config.getBoardToken(), e.getMessage());
            return CollectionResult.empty(source());
        }

        return CollectionResult.of(source(), payloads, warnings);
    }

    private RawJobPayload toPayload(JsonNode job, JobSourceConfig config) throws Exception {
        String sourceJobId = job.path("id").asText();
        String title = job.path("text").asText();
        String description = job.path("descriptionPlain").asText("");
        String applyUrl = job.path("applyUrl").asText();
        String hostedUrl = job.path("hostedUrl").asText(applyUrl);
        String rawJson = objectMapper.writeValueAsString(job);
        String contentHash = sha256(description);

        return new RawJobPayload(
                source(),
                sourceJobId,
                title,
                config.getCompanyName(),
                description,
                config.getCountryHint(),
                hostedUrl,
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

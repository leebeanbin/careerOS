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
import org.springframework.web.util.UriComponentsBuilder;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

/**
 * Collects job postings from Wanted (원티드).
 * Uses the publicly accessible REST API that the Wanted web client uses.
 * Requires no API key — relies on open job board endpoints.
 * boardToken on JobSourceConfig maps to a Wanted job_category tag ID (e.g. "872" for developers).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class WantedCollector implements JobCollector {

    private static final int PAGE_LIMIT = 100;

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;

    @Value("${app.collector.wanted.api-url:https://www.wanted.co.kr/api/v4/jobs}")
    private String apiUrl;

    @Override
    public JobSource source() { return JobSource.WANTED; }

    @Override
    public boolean supports(JobSourceConfig config) {
        return config.getSource() == JobSource.WANTED;
    }

    @Override
    public CollectionResult collect(JobSourceConfig config, JobCollectionRequest request) {
        List<RawJobPayload> payloads = new ArrayList<>();
        List<String> warnings = new ArrayList<>();

        String country = config.getCountryHint() != null ? config.getCountryHint().toLowerCase() : "kr";
        String tagTypeId = config.getBoardToken() != null ? config.getBoardToken() : "872";
        int offset = 0;

        try {
            while (true) {
                String url = UriComponentsBuilder.fromHttpUrl(apiUrl)
                        .queryParam("job_sort", "job.latest_order")
                        .queryParam("limit", PAGE_LIMIT)
                        .queryParam("offset", offset)
                        .queryParam("country", country)
                        .queryParam("tag_type_ids", tagTypeId)
                        .build().toUriString();

                HttpHeaders headers = new HttpHeaders();
                headers.set("Accept", "application/json, text/plain, */*");
                headers.set("Referer", "https://www.wanted.co.kr/");
                ResponseEntity<String> response = restTemplate.exchange(
                        url, HttpMethod.GET, new HttpEntity<>(headers), String.class);

                JsonNode root = objectMapper.readTree(response.getBody());
                JsonNode data = root.path("data");

                if (!data.isArray() || data.size() == 0) break;

                for (JsonNode job : data) {
                    try {
                        payloads.add(toPayload(job, config));
                    } catch (Exception e) {
                        warnings.add("Failed to parse Wanted job id=" + job.path("id").asText() + ": " + e.getMessage());
                    }
                }

                JsonNode links = root.path("links");
                String nextUrl = links.path("next_url").asText("");
                if (nextUrl.isBlank()) break;
                offset += PAGE_LIMIT;
            }
        } catch (Exception e) {
            log.error("Wanted collection failed: {}", e.getMessage());
            if (payloads.isEmpty()) return CollectionResult.empty(source());
        }

        return CollectionResult.of(source(), payloads, warnings);
    }

    private RawJobPayload toPayload(JsonNode job, JobSourceConfig config) throws Exception {
        String sourceJobId = job.path("id").asText();
        String title = job.path("title").asText();
        String companyName = job.path("company").path("name").asText(
                config.getCompanyName() != null ? config.getCompanyName() : "");
        String country = job.path("address").path("country").asText(
                config.getCountryHint() != null ? config.getCountryHint() : "KR").toUpperCase();
        String jobUrl = "https://www.wanted.co.kr/wd/" + sourceJobId;
        String description = job.path("position").asText("") + " " + job.path("job_category").path("name").asText("");
        String rawJson = objectMapper.writeValueAsString(job);
        String contentHash = sha256(rawJson);

        return new RawJobPayload(
                source(),
                sourceJobId,
                title,
                companyName,
                description.strip(),
                country,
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

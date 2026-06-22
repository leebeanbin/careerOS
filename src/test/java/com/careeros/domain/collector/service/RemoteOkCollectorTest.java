package com.careeros.domain.collector.service;

import com.careeros.domain.collector.dto.CollectionResult;
import com.careeros.domain.collector.entity.JobSourceConfig;
import com.careeros.domain.job.entity.JobSource;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.RestTemplate;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static org.assertj.core.api.Assertions.assertThat;

class RemoteOkCollectorTest {

    WireMockServer wireMock;
    RemoteOkCollector collector;

    final JobSourceConfig config = JobSourceConfig.of(JobSource.REMOTEOK, null, null, null);

    @BeforeEach
    void setUp() {
        wireMock = new WireMockServer(WireMockConfiguration.options().dynamicPort());
        wireMock.start();
        collector = new RemoteOkCollector(new RestTemplate(), new ObjectMapper());
        ReflectionTestUtils.setField(collector, "apiUrl", "http://localhost:" + wireMock.port() + "/api");
    }

    @AfterEach
    void tearDown() {
        wireMock.stop();
    }

    private static final String REMOTEOK_RESPONSE = """
            [
              { "legal": "This is metadata, not a job" },
              {
                "id": "rok-001",
                "epoch": 1700000000,
                "date": "2024-01-01T00:00:00+00:00",
                "company": "Stripe",
                "position": "Senior Backend Engineer",
                "tags": ["java", "spring", "remote"],
                "description": "<p>We are building the next generation payment infrastructure.</p>",
                "url": "https://remoteok.com/remote-jobs/rok-001",
                "apply_url": "https://stripe.com/jobs/rok-001"
              },
              {
                "id": "rok-002",
                "epoch": 1700000100,
                "date": "2024-01-01T00:01:00+00:00",
                "company": "Linear",
                "position": "Frontend Engineer",
                "tags": ["react", "typescript"],
                "description": "<p>Build the best project management tool.</p>",
                "url": "https://remoteok.com/remote-jobs/rok-002",
                "apply_url": "https://linear.app/jobs/rok-002"
              }
            ]
            """;

    @Test
    void supports_remoteOkConfig_returnsTrue() {
        assertThat(collector.supports(config)).isTrue();
    }

    @Test
    void supports_otherSource_returnsFalse() {
        assertThat(collector.supports(
                JobSourceConfig.of(JobSource.GREENHOUSE, "Corp", "token", "US"))).isFalse();
    }

    @Test
    void source_returnsRemoteOk() {
        assertThat(collector.source()).isEqualTo(JobSource.REMOTEOK);
    }

    @Test
    void collect_successfulResponse_skipsMetadataAndReturnsJobs() {
        wireMock.stubFor(get(urlPathEqualTo("/api"))
                .willReturn(okJson(REMOTEOK_RESPONSE)));

        CollectionResult result = collector.collect(config, null);

        assertThat(result.payloads()).hasSize(2);
        assertThat(result.payloads().get(0).sourceJobId()).isEqualTo("rok-001");
        assertThat(result.payloads().get(0).title()).isEqualTo("Senior Backend Engineer");
        assertThat(result.payloads().get(0).companyName()).isEqualTo("Stripe");
        assertThat(result.payloads().get(0).country()).isEqualTo("REMOTE");
        assertThat(result.payloads().get(0).applyUrl()).isEqualTo("https://stripe.com/jobs/rok-001");
        assertThat(result.payloads().get(0).contentHash()).isNotBlank();
        assertThat(result.payloads().get(1).sourceJobId()).isEqualTo("rok-002");
    }

    @Test
    void collect_emptyArray_returnsEmpty() {
        wireMock.stubFor(get(urlPathEqualTo("/api"))
                .willReturn(okJson("[]")));

        CollectionResult result = collector.collect(config, null);

        assertThat(result.payloads()).isEmpty();
    }

    @Test
    void collect_apiReturns429_returnsEmptyResult() {
        wireMock.stubFor(get(urlPathEqualTo("/api"))
                .willReturn(aResponse().withStatus(429)));

        CollectionResult result = collector.collect(config, null);

        assertThat(result.payloads()).isEmpty();
        assertThat(result.source()).isEqualTo(JobSource.REMOTEOK);
    }

    @Test
    void collect_withTagFilter_appendsTagParam() {
        JobSourceConfig tagConfig = JobSourceConfig.of(JobSource.REMOTEOK, null, "java", null);
        wireMock.stubFor(get(urlPathEqualTo("/api"))
                .withQueryParam("tags", equalTo("java"))
                .willReturn(okJson(REMOTEOK_RESPONSE)));

        CollectionResult result = collector.collect(tagConfig, null);

        assertThat(result.payloads()).hasSize(2);
    }
}

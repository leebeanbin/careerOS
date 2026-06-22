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

class GreenhouseCollectorTest {

    WireMockServer wireMock;
    GreenhouseCollector collector;

    final JobSourceConfig config = JobSourceConfig.of(JobSource.GREENHOUSE, "Stripe", "stripe-token", "US");

    @BeforeEach
    void setUp() {
        wireMock = new WireMockServer(WireMockConfiguration.options().dynamicPort());
        wireMock.start();
        collector = new GreenhouseCollector(new RestTemplate(), new ObjectMapper());
        ReflectionTestUtils.setField(collector, "apiBaseUrl", "http://localhost:" + wireMock.port());
    }

    @AfterEach
    void tearDown() {
        wireMock.stop();
    }

    @Test
    void collect_successfulResponse_returnsPayloads() {
        wireMock.stubFor(get(urlPathEqualTo("/v1/boards/stripe-token/jobs"))
                .willReturn(okJson("""
                        {
                          "jobs": [
                            {
                              "id": "gh-001",
                              "title": "Backend Engineer",
                              "content": "We use Java and Kubernetes.",
                              "absolute_url": "https://boards.greenhouse.io/stripe/jobs/gh-001"
                            },
                            {
                              "id": "gh-002",
                              "title": "Frontend Engineer",
                              "content": "We use React.",
                              "absolute_url": "https://boards.greenhouse.io/stripe/jobs/gh-002"
                            }
                          ]
                        }
                        """)));

        CollectionResult result = collector.collect(config, null);

        assertThat(result.payloads()).hasSize(2);
        assertThat(result.payloads().get(0).sourceJobId()).isEqualTo("gh-001");
        assertThat(result.payloads().get(0).title()).isEqualTo("Backend Engineer");
        assertThat(result.payloads().get(0).companyName()).isEqualTo("Stripe");
        assertThat(result.payloads().get(0).contentHash()).isNotBlank();
        assertThat(result.payloads().get(1).sourceJobId()).isEqualTo("gh-002");
    }

    @Test
    void collect_emptyJobList_returnsEmptyResult() {
        wireMock.stubFor(get(urlPathEqualTo("/v1/boards/stripe-token/jobs"))
                .willReturn(okJson("""
                        {"jobs": []}
                        """)));

        CollectionResult result = collector.collect(config, null);

        assertThat(result.payloads()).isEmpty();
        assertThat(result.warnings()).isEmpty();
    }

    @Test
    void collect_apiReturns503_returnsEmptyResult() {
        wireMock.stubFor(get(urlPathEqualTo("/v1/boards/stripe-token/jobs"))
                .willReturn(serviceUnavailable()));

        CollectionResult result = collector.collect(config, null);

        assertThat(result.payloads()).isEmpty();
    }

    @Test
    void collect_jobWithoutId_parsedAsEmpty() {
        wireMock.stubFor(get(urlPathEqualTo("/v1/boards/stripe-token/jobs"))
                .willReturn(okJson("""
                        {
                          "jobs": [
                            {
                              "id": "gh-good",
                              "title": "Good Job",
                              "content": "Java",
                              "absolute_url": "https://boards.greenhouse.io/stripe/jobs/gh-good"
                            },
                            {
                              "id": "gh-no-title",
                              "content": "No title job",
                              "absolute_url": "https://boards.greenhouse.io/stripe/jobs/gh-no-title"
                            }
                          ]
                        }
                        """)));

        CollectionResult result = collector.collect(config, null);

        assertThat(result.payloads()).hasSize(2);
        assertThat(result.payloads().get(0).sourceJobId()).isEqualTo("gh-good");
        assertThat(result.payloads().get(1).sourceJobId()).isEqualTo("gh-no-title");
    }
}

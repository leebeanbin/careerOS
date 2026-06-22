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

class LeverCollectorTest {

    WireMockServer wireMock;
    LeverCollector collector;

    final JobSourceConfig config = JobSourceConfig.of(JobSource.LEVER, "Acme Corp", "acme", "KR");

    @BeforeEach
    void setUp() {
        wireMock = new WireMockServer(WireMockConfiguration.options().dynamicPort());
        wireMock.start();
        collector = new LeverCollector(new RestTemplate(), new ObjectMapper());
        ReflectionTestUtils.setField(collector, "apiBaseUrl", "http://localhost:" + wireMock.port());
    }

    @AfterEach
    void tearDown() {
        wireMock.stop();
    }

    @Test
    void collect_successfulResponse_returnsPayloads() {
        wireMock.stubFor(get(urlPathEqualTo("/v0/postings/acme"))
                .willReturn(okJson("""
                        [
                          {
                            "id": "lv-001",
                            "text": "Backend Engineer",
                            "descriptionPlain": "We build great products.",
                            "applyUrl": "https://jobs.lever.co/acme/lv-001/apply",
                            "hostedUrl": "https://jobs.lever.co/acme/lv-001"
                          }
                        ]
                        """)));

        CollectionResult result = collector.collect(config, null);

        assertThat(result.payloads()).hasSize(1);
        assertThat(result.payloads().get(0).sourceJobId()).isEqualTo("lv-001");
        assertThat(result.payloads().get(0).title()).isEqualTo("Backend Engineer");
        assertThat(result.payloads().get(0).companyName()).isEqualTo("Acme Corp");
        assertThat(result.payloads().get(0).applyUrl()).isEqualTo("https://jobs.lever.co/acme/lv-001/apply");
        assertThat(result.payloads().get(0).contentHash()).isNotBlank();
    }

    @Test
    void collect_emptyArray_returnsEmptyResult() {
        wireMock.stubFor(get(urlPathEqualTo("/v0/postings/acme"))
                .willReturn(okJson("[]")));

        CollectionResult result = collector.collect(config, null);

        assertThat(result.payloads()).isEmpty();
    }

    @Test
    void collect_apiReturns429_returnsEmptyResult() {
        wireMock.stubFor(get(urlPathEqualTo("/v0/postings/acme"))
                .willReturn(aResponse().withStatus(429)));

        CollectionResult result = collector.collect(config, null);

        assertThat(result.payloads()).isEmpty();
    }
}

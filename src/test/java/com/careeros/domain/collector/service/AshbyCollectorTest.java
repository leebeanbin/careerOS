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

class AshbyCollectorTest {

    WireMockServer wireMock;
    AshbyCollector collector;

    final JobSourceConfig config = JobSourceConfig.of(JobSource.ASHBY, "Linear", "linear", "US");

    @BeforeEach
    void setUp() {
        wireMock = new WireMockServer(WireMockConfiguration.options().dynamicPort());
        wireMock.start();
        collector = new AshbyCollector(new RestTemplate(), new ObjectMapper());
        ReflectionTestUtils.setField(collector, "apiKey", "test-ashby-key");
    }

    @AfterEach
    void tearDown() {
        wireMock.stop();
    }

    @Test
    void supports_withApiKeyAndBoardToken_returnsTrue() {
        assertThat(collector.supports(config)).isTrue();
    }

    @Test
    void supports_missingApiKey_returnsFalse() {
        ReflectionTestUtils.setField(collector, "apiKey", "");
        assertThat(collector.supports(config)).isFalse();
    }

    @Test
    void supports_missingBoardToken_returnsFalse() {
        JobSourceConfig noToken = JobSourceConfig.of(JobSource.ASHBY, "Linear", null, "US");
        assertThat(collector.supports(noToken)).isFalse();
    }

    @Test
    void collect_noApiKey_returnsEmpty() {
        ReflectionTestUtils.setField(collector, "apiKey", "");
        CollectionResult result = collector.collect(config, null);
        assertThat(result.payloads()).isEmpty();
    }

    @Test
    void collect_networkError_returnsEmpty() {
        // apiKey is set but API_URL points to real Ashby — connection refused in test
        ReflectionTestUtils.setField(collector, "apiKey", "real-looking-key");
        CollectionResult result = collector.collect(config, null);
        assertThat(result.payloads()).isEmpty();
        assertThat(result.source()).isEqualTo(JobSource.ASHBY);
    }

    @Test
    void source_returnsAshby() {
        assertThat(collector.source()).isEqualTo(JobSource.ASHBY);
    }
}

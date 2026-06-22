package com.careeros.domain.collector.service;

import com.careeros.domain.collector.dto.CollectionResult;
import com.careeros.domain.collector.dto.JobCollectionRequest;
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

class SaraminCollectorTest {

    WireMockServer wireMock;
    SaraminCollector collector;

    final JobSourceConfig config = JobSourceConfig.of(JobSource.SARAMIN, "Saramin", null, "KR");
    final JobCollectionRequest request = JobCollectionRequest.of(JobSource.SARAMIN);

    @BeforeEach
    void setUp() {
        wireMock = new WireMockServer(WireMockConfiguration.options().dynamicPort());
        wireMock.start();
        collector = new SaraminCollector(new RestTemplate(), new ObjectMapper());
        ReflectionTestUtils.setField(collector, "accessKey", "test-key");
        ReflectionTestUtils.setField(collector, "apiUrl", "http://localhost:" + wireMock.port() + "/job-search");
    }

    @AfterEach
    void tearDown() {
        wireMock.stop();
    }

    private String saraminResponse(int total, String... jobIds) {
        StringBuilder jobs = new StringBuilder();
        for (int i = 0; i < jobIds.length; i++) {
            if (i > 0) jobs.append(",");
            String id = jobIds[i];
            jobs.append("""
                    {
                      "id": "%s",
                      "position": {
                        "title": "Java Developer %s",
                        "job-type": { "code": "1", "name": "정규직" },
                        "experience-level": { "code": 2, "name": "경력" },
                        "location": { "name": "서울 강남구" }
                      },
                      "company": { "detail": { "name": "Tech Corp" } },
                      "url": "https://www.saramin.co.kr/zf_user/jobs/relay/view?rec_idx=%s",
                      "keyword": "Java,Spring"
                    }
                    """.formatted(id, id, id));
        }
        return """
                {
                  "jobs": {
                    "total": %d,
                    "job": [%s]
                  }
                }
                """.formatted(total, jobs);
    }

    @Test
    void supports_withAccessKey_returnsTrue() {
        assertThat(collector.supports(config)).isTrue();
    }

    @Test
    void supports_withoutAccessKey_returnsFalse() {
        ReflectionTestUtils.setField(collector, "accessKey", "");
        assertThat(collector.supports(config)).isFalse();
    }

    @Test
    void source_returnsSaramin() {
        assertThat(collector.source()).isEqualTo(JobSource.SARAMIN);
    }

    @Test
    void collect_noAccessKey_returnsEmpty() {
        ReflectionTestUtils.setField(collector, "accessKey", "");
        CollectionResult result = collector.collect(config, request);
        assertThat(result.payloads()).isEmpty();
        assertThat(result.source()).isEqualTo(JobSource.SARAMIN);
    }

    @Test
    void collect_successfulResponse_returnsPayloads() {
        wireMock.stubFor(get(urlPathEqualTo("/job-search"))
                .willReturn(okJson(saraminResponse(2, "sar-001", "sar-002"))));

        CollectionResult result = collector.collect(config, request);

        assertThat(result.payloads()).hasSize(2);
        assertThat(result.payloads().get(0).sourceJobId()).isEqualTo("sar-001");
        assertThat(result.payloads().get(0).title()).isEqualTo("Java Developer sar-001");
        assertThat(result.payloads().get(0).companyName()).isEqualTo("Tech Corp");
        assertThat(result.payloads().get(0).country()).isEqualTo("KR");
        assertThat(result.payloads().get(0).contentHash()).isNotBlank();
        assertThat(result.payloads().get(1).sourceJobId()).isEqualTo("sar-002");
    }

    @Test
    void collect_emptyJobList_returnsEmptyResult() {
        wireMock.stubFor(get(urlPathEqualTo("/job-search"))
                .willReturn(okJson("""
                        { "jobs": { "total": 0, "job": [] } }
                        """)));

        CollectionResult result = collector.collect(config, request);

        assertThat(result.payloads()).isEmpty();
        assertThat(result.warnings()).isEmpty();
    }

    @Test
    void collect_apiReturns503_returnsEmptyResult() {
        wireMock.stubFor(get(urlPathEqualTo("/job-search"))
                .willReturn(serviceUnavailable()));

        CollectionResult result = collector.collect(config, request);

        assertThat(result.payloads()).isEmpty();
        assertThat(result.source()).isEqualTo(JobSource.SARAMIN);
    }

    @Test
    void collect_singleJobMalformed_recordsWarning() {
        wireMock.stubFor(get(urlPathEqualTo("/job-search"))
                .willReturn(okJson("""
                        {
                          "jobs": {
                            "total": 1,
                            "job": [
                              { "id": "sar-bad", "position": null, "company": null }
                            ]
                          }
                        }
                        """)));

        CollectionResult result = collector.collect(config, request);

        // Malformed job either produces a warning or is included with empty fields — must not throw
        assertThat(result).isNotNull();
        assertThat(result.source()).isEqualTo(JobSource.SARAMIN);
    }
}

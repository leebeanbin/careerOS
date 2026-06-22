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

class WantedCollectorTest {

    WireMockServer wireMock;
    WantedCollector collector;

    final JobSourceConfig config = JobSourceConfig.of(JobSource.WANTED, null, "872", "KR");

    @BeforeEach
    void setUp() {
        wireMock = new WireMockServer(WireMockConfiguration.options().dynamicPort());
        wireMock.start();
        collector = new WantedCollector(new RestTemplate(), new ObjectMapper());
        ReflectionTestUtils.setField(collector, "apiUrl", "http://localhost:" + wireMock.port() + "/api/v4/jobs");
    }

    @AfterEach
    void tearDown() {
        wireMock.stop();
    }

    @Test
    void supports_wantedConfig_returnsTrue() {
        assertThat(collector.supports(config)).isTrue();
    }

    @Test
    void supports_otherSource_returnsFalse() {
        assertThat(collector.supports(
                JobSourceConfig.of(JobSource.GREENHOUSE, "Corp", "token", "US"))).isFalse();
    }

    @Test
    void source_returnsWanted() {
        assertThat(collector.source()).isEqualTo(JobSource.WANTED);
    }

    @Test
    void collect_successfulResponse_returnsPayloads() {
        wireMock.stubFor(get(urlPathEqualTo("/api/v4/jobs"))
                .willReturn(okJson("""
                        {
                          "data": [
                            {
                              "id": 12345,
                              "title": "백엔드 개발자",
                              "company": { "name": "카카오" },
                              "address": { "country": "kr" },
                              "position": "백엔드 엔지니어",
                              "job_category": { "name": "서버/백엔드 개발자" }
                            },
                            {
                              "id": 67890,
                              "title": "프론트엔드 개발자",
                              "company": { "name": "네이버" },
                              "address": { "country": "kr" },
                              "position": "프론트엔드 엔지니어",
                              "job_category": { "name": "프론트엔드 개발자" }
                            }
                          ],
                          "links": { "next_url": "" }
                        }
                        """)));

        CollectionResult result = collector.collect(config, null);

        assertThat(result.payloads()).hasSize(2);
        assertThat(result.payloads().get(0).sourceJobId()).isEqualTo("12345");
        assertThat(result.payloads().get(0).title()).isEqualTo("백엔드 개발자");
        assertThat(result.payloads().get(0).companyName()).isEqualTo("카카오");
        assertThat(result.payloads().get(0).country()).isEqualTo("KR");
        assertThat(result.payloads().get(0).sourceUrl()).contains("wanted.co.kr/wd/12345");
        assertThat(result.payloads().get(0).contentHash()).isNotBlank();
    }

    @Test
    void collect_emptyData_returnsEmptyResult() {
        wireMock.stubFor(get(urlPathEqualTo("/api/v4/jobs"))
                .willReturn(okJson("""
                        { "data": [], "links": { "next_url": "" } }
                        """)));

        CollectionResult result = collector.collect(config, null);

        assertThat(result.payloads()).isEmpty();
        assertThat(result.warnings()).isEmpty();
    }

    @Test
    void collect_apiReturns500_returnsEmptyResult() {
        wireMock.stubFor(get(urlPathEqualTo("/api/v4/jobs"))
                .willReturn(serverError()));

        CollectionResult result = collector.collect(config, null);

        assertThat(result.payloads()).isEmpty();
        assertThat(result.source()).isEqualTo(JobSource.WANTED);
    }
}

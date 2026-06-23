package com.careeros.domain.digest.service;

import com.careeros.BaseIntegrationTest;
import com.careeros.global.outbound.NotificationChannelRouter;
import com.careeros.global.outbound.dto.DinoJobDigestPayload;
import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.util.List;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static org.assertj.core.api.Assertions.assertThatNoException;

class DailyDigestWebhookIntegrationTest extends BaseIntegrationTest {

    // WireMock port fixed so DynamicPropertySource can reference it before instance creation
    static final int WIREMOCK_PORT = 18901;
    static final WireMockServer wireMock = new WireMockServer(
            WireMockConfiguration.options().port(WIREMOCK_PORT));

    static {
        wireMock.start();
    }

    @DynamicPropertySource
    static void dinobotProps(DynamicPropertyRegistry r) {
        r.add("app.dinobot.base-url", () -> "http://localhost:" + WIREMOCK_PORT);
        r.add("app.dinobot.webhook-secret", () -> "integration-test-secret");
    }

    @Autowired
    NotificationChannelRouter channelRouter;

    @BeforeEach
    void resetStubs() {
        wireMock.resetAll();
        wireMock.stubFor(post(urlEqualTo("/careeros/jobs/daily"))
                .withHeader("X-Webhook-Secret", equalTo("integration-test-secret"))
                .willReturn(aResponse().withStatus(200)));
    }

    @AfterEach
    void verifyNoUnmatchedRequests() {
        wireMock.checkForUnmatchedRequests();
    }

    @Test
    void send_digestPayload_routerForwardsToDiscordWithSecret() {
        DinoJobDigestPayload payload = new DinoJobDigestPayload("2026-06-23",
                List.of(new DinoJobDigestPayload.UserDigestSection(1L, List.of())));

        assertThatNoException().isThrownBy(() -> channelRouter.send(payload));

        wireMock.verify(1, postRequestedFor(urlEqualTo("/careeros/jobs/daily"))
                .withHeader("X-Webhook-Secret", equalTo("integration-test-secret")));
    }

    @Test
    void send_emptyPayload_stillPostsToWebhook() {
        DinoJobDigestPayload empty = new DinoJobDigestPayload("2026-06-23", List.of());

        assertThatNoException().isThrownBy(() -> channelRouter.send(empty));

        wireMock.verify(1, postRequestedFor(urlEqualTo("/careeros/jobs/daily")));
    }
}

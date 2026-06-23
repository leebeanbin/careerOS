package com.careeros.global.outbound;

import com.careeros.global.outbound.discord.DiscordWebhookChannel;
import com.careeros.global.outbound.dto.DinoJobDigestPayload;
import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.util.List;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DiscordWebhookChannelTest {

    WireMockServer wireMock;
    DiscordWebhookChannel channel;

    @BeforeEach
    void setUp() {
        wireMock = new WireMockServer(WireMockConfiguration.options().dynamicPort());
        wireMock.start();
        channel = new DiscordWebhookChannel(
                RestClient.builder().requestFactory(new SimpleClientHttpRequestFactory()),
                "http://localhost:" + wireMock.port(),
                "test-secret"
        );
    }

    @AfterEach
    void tearDown() {
        wireMock.stop();
    }

    @Test
    void send_validPayload_postsWithSecret() {
        wireMock.stubFor(post(urlEqualTo("/careeros/jobs/daily"))
                .withHeader("X-Webhook-Secret", equalTo("test-secret"))
                .willReturn(aResponse().withStatus(200).withBody("ok")));

        DinoJobDigestPayload payload = new DinoJobDigestPayload("2026-06-23", List.of());

        channel.send(payload);

        wireMock.verify(1, postRequestedFor(urlEqualTo("/careeros/jobs/daily"))
                .withHeader("X-Webhook-Secret", equalTo("test-secret")));
    }

    @Test
    void send_serverReturns400_propagatesException() {
        wireMock.stubFor(post(urlEqualTo("/careeros/jobs/daily"))
                .willReturn(aResponse().withStatus(400)));

        DinoJobDigestPayload payload = new DinoJobDigestPayload("2026-06-23", List.of());

        assertThatThrownBy(() -> channel.send(payload))
                .isInstanceOf(Exception.class);
    }
}

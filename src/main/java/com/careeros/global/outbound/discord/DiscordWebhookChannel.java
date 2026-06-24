package com.careeros.global.outbound.discord;

import com.careeros.global.outbound.NotificationChannel;
import com.careeros.global.outbound.dto.DinoJobDigestPayload;
import com.careeros.global.outbound.dto.MatchAlertPayload;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
@Slf4j
public class DiscordWebhookChannel implements NotificationChannel {

    private final RestClient restClient;
    private final String webhookSecret;

    public DiscordWebhookChannel(
            RestClient.Builder restClientBuilder,
            @Value("${app.dinobot.base-url:http://localhost:8001}") String dinobotBaseUrl,
            @Value("${app.dinobot.webhook-secret:}") String webhookSecret) {
        this.restClient = restClientBuilder.baseUrl(dinobotBaseUrl).build();
        this.webhookSecret = webhookSecret;
    }

    @Override
    public void send(DinoJobDigestPayload payload) {
        restClient.post()
                .uri("/careeros/jobs/daily")
                .header("X-Webhook-Secret", webhookSecret)
                .body(payload)
                .retrieve()
                .toBodilessEntity();
        log.info("[discord] digest sent for date={}", payload.digestDate());
    }

    @Override
    public void sendMatchAlert(MatchAlertPayload payload) {
        restClient.post()
                .uri("/careeros/match-alert")
                .header("X-Webhook-Secret", webhookSecret)
                .body(payload)
                .retrieve()
                .toBodilessEntity();
        log.info("[discord] match-alert sent for userId={} jobId={} score={}", payload.userId(), payload.jobId(), payload.score());
    }
}

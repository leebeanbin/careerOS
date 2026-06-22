package com.careeros.global.outbound.telegram;

import com.careeros.global.outbound.NotificationChannel;
import com.careeros.global.outbound.dto.DinoJobDigestPayload;
import com.careeros.global.outbound.dto.JobCardDto;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.Map;

@Component
@ConditionalOnProperty(name = "app.telegram.enabled", havingValue = "true")
@Slf4j
public class TelegramNotificationChannel implements NotificationChannel {

    private final RestClient restClient;
    private final String chatId;

    public TelegramNotificationChannel(
            RestClient.Builder restClientBuilder,
            @Value("${app.telegram.bot-token}") String botToken,
            @Value("${app.telegram.chat-id}") String chatId) {
        this.restClient = restClientBuilder
                .baseUrl("https://api.telegram.org/bot" + botToken)
                .build();
        this.chatId = chatId;
    }

    @Override
    public void send(DinoJobDigestPayload payload) {
        String text = buildMarkdownMessage(payload);
        restClient.post()
                .uri("/sendMessage")
                .body(Map.of("chat_id", chatId, "text", text, "parse_mode", "MarkdownV2"))
                .retrieve()
                .toBodilessEntity();
        log.info("[telegram] digest sent for date={}", payload.digestDate());
    }

    private String buildMarkdownMessage(DinoJobDigestPayload payload) {
        StringBuilder sb = new StringBuilder();
        sb.append("*🔍 오늘의 채용 공고 \\(").append(escape(payload.digestDate())).append("\\)*\n\n");

        for (DinoJobDigestPayload.UserDigestSection section : payload.sections()) {
            for (JobCardDto job : section.topJobs()) {
                sb.append(String.format("*\\[%.0f점\\] %s @ %s*\n",
                        job.score(), escape(job.title()), escape(job.companyName())));
                if (!job.matchedSkills().isEmpty()) {
                    sb.append("✅ ").append(escape(String.join(", ", job.matchedSkills()))).append("\n");
                }
                if (!job.missingSkills().isEmpty()) {
                    sb.append("❌ ").append(escape(String.join(", ", job.missingSkills()))).append("\n");
                }
                if (job.applyUrl() != null) {
                    sb.append("🔗 [지원하기](").append(job.applyUrl()).append(")\n");
                }
                sb.append("\n");
            }
        }
        return sb.toString();
    }

    private String escape(String text) {
        if (text == null) return "";
        return text.replaceAll("([_*\\[\\]()~`>#+=|{}.!\\-])", "\\\\$1");
    }
}

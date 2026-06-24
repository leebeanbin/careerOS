package com.careeros.global.outbound;

import com.careeros.global.outbound.dto.DinoJobDigestPayload;
import com.careeros.global.outbound.dto.MatchAlertPayload;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class NotificationChannelRouter {

    private final List<NotificationChannel> channels;

    public void send(DinoJobDigestPayload payload) {
        for (NotificationChannel channel : channels) {
            try {
                channel.send(payload);
            } catch (Exception e) {
                log.error("Failed to send digest via channel {}: {}", channel.getClass().getSimpleName(), e.getMessage());
            }
        }
    }

    public void sendMatchAlert(MatchAlertPayload payload) {
        for (NotificationChannel channel : channels) {
            try {
                channel.sendMatchAlert(payload);
            } catch (Exception e) {
                log.error("Failed to send match-alert via channel {}: {}", channel.getClass().getSimpleName(), e.getMessage());
            }
        }
    }
}

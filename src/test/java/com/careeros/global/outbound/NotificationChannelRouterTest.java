package com.careeros.global.outbound;

import com.careeros.global.outbound.dto.DinoJobDigestPayload;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificationChannelRouterTest {

    @Test
    void send_allActiveChannels_callsEach() {
        NotificationChannel discord = mock(NotificationChannel.class);
        NotificationChannel telegram = mock(NotificationChannel.class);
        NotificationChannelRouter router = new NotificationChannelRouter(List.of(discord, telegram));
        DinoJobDigestPayload payload = new DinoJobDigestPayload("2026-06-22", List.of());

        router.send(payload);

        verify(discord).send(payload);
        verify(telegram).send(payload);
    }

    @Test
    void send_oneChannelThrows_othersStillCalled() {
        NotificationChannel discord = mock(NotificationChannel.class);
        NotificationChannel telegram = mock(NotificationChannel.class);
        doThrow(new RuntimeException("discord error")).when(discord).send(any());
        NotificationChannelRouter router = new NotificationChannelRouter(List.of(discord, telegram));
        DinoJobDigestPayload payload = new DinoJobDigestPayload("2026-06-22", List.of());

        router.send(payload);

        verify(telegram).send(payload);
    }

    @Test
    void send_noChannels_doesNotThrow() {
        NotificationChannelRouter router = new NotificationChannelRouter(List.of());
        DinoJobDigestPayload payload = new DinoJobDigestPayload("2026-06-22", List.of());

        router.send(payload);
    }
}

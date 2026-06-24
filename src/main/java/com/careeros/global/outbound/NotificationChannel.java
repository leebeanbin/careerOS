package com.careeros.global.outbound;

import com.careeros.global.outbound.dto.DinoJobDigestPayload;
import com.careeros.global.outbound.dto.MatchAlertPayload;

public interface NotificationChannel {
    void send(DinoJobDigestPayload payload);

    default void sendMatchAlert(MatchAlertPayload payload) {}
}

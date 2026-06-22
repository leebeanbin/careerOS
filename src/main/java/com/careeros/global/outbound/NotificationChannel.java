package com.careeros.global.outbound;

import com.careeros.global.outbound.dto.DinoJobDigestPayload;

public interface NotificationChannel {
    void send(DinoJobDigestPayload payload);
}

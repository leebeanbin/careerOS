package com.careeros.domain.notification.event;

public record NotificationCreatedEvent(
        Long userId,
        String notificationId,
        String type,
        String message
) {}

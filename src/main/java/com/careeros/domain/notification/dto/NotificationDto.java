package com.careeros.domain.notification.dto;

import com.careeros.domain.notification.entity.NotificationType;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public class NotificationDto {

    public record ListItem(
            String notificationId,
            NotificationType type,
            String message,
            Map<String, String> metadata,
            boolean read,
            LocalDateTime createdAt
    ) {}

    public record ListResponse(List<ListItem> notifications, String nextCursor, boolean hasNext) {}
}

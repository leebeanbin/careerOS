package com.careeros.domain.notification.service;

import com.careeros.domain.notification.dto.NotificationDto;
import com.careeros.domain.notification.entity.NotificationType;

import java.util.Map;

public interface NotificationService {
    void createNotification(Long userId, NotificationType type, String message, Map<String, String> metadata);
    NotificationDto.ListResponse list(Long userId, String cursor, int size);
    void markRead(Long userId, String notificationId);
    void markAllRead(Long userId);
    void delete(Long userId, String notificationId);
}

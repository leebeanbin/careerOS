package com.careeros.domain.notification.service;

import com.careeros.domain.notification.dto.NotificationDto;
import com.careeros.domain.notification.entity.Notification;
import com.careeros.domain.notification.entity.NotificationType;
import com.careeros.domain.notification.event.NotificationCreatedEvent;
import com.careeros.domain.notification.repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationServiceImpl implements NotificationService {

    private final NotificationRepository notificationRepository;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    @Transactional
    public void createNotification(Long userId, NotificationType type, String message,
                                    Map<String, String> metadata) {
        Notification notification = Notification.of(userId, type, message, metadata);
        notificationRepository.save(notification);
        eventPublisher.publishEvent(new NotificationCreatedEvent(userId, notification.getId(), type.name(), message));
        log.debug("Notification created: userId={} type={}", userId, type);
    }

    @Override
    @Transactional(readOnly = true)
    public NotificationDto.ListResponse list(Long userId, String cursor, int size) {
        int fetchSize = Math.min(size + 1, 51);
        List<Notification> notifications = notificationRepository.findByUserIdUnreadFirst(
                userId, cursor, fetchSize);

        boolean hasNext = notifications.size() > size;
        List<Notification> page = hasNext ? notifications.subList(0, size) : notifications;
        String nextCursor = hasNext ? page.get(page.size() - 1).getId() : null;

        List<NotificationDto.ListItem> items = page.stream()
                .map(n -> new NotificationDto.ListItem(
                        n.getId(), n.getType(), n.getMessage(),
                        n.getMetadata(), n.isRead(), n.getCreatedAt()))
                .toList();

        return new NotificationDto.ListResponse(items, nextCursor, hasNext);
    }

    @Override
    @Transactional
    public void markRead(Long userId, String notificationId) {
        Notification notification = notificationRepository.getByIdOrThrow(notificationId);
        notification.assertOwnership(userId);
        notification.markRead();
        notificationRepository.save(notification);
    }

    @Override
    @Transactional
    public void markAllRead(Long userId) {
        notificationRepository.markAllReadByUserId(userId);
    }

    @Override
    @Transactional
    public void delete(Long userId, String notificationId) {
        Notification notification = notificationRepository.getByIdOrThrow(notificationId);
        notification.assertOwnership(userId);
        notificationRepository.deleteById(notificationId);
    }
}

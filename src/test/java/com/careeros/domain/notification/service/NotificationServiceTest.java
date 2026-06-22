package com.careeros.domain.notification.service;

import com.careeros.domain.notification.entity.Notification;
import com.careeros.domain.notification.entity.NotificationType;
import com.careeros.domain.notification.repository.NotificationRepository;
import com.careeros.global.exception.DomainException;
import com.careeros.global.exception.ErrorCode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.lang.reflect.Field;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock NotificationRepository notificationRepository;
    @Mock ApplicationEventPublisher eventPublisher;
    @InjectMocks NotificationServiceImpl notificationService;

    private Notification buildNotification(String id, Long ownerId) {
        Notification n = Notification.of(ownerId, NotificationType.STRONG_MATCH_FOUND, "Test", Map.of());
        setField(n, "id", id);
        return n;
    }

    @Test
    void markRead_ownerCanMarkRead() {
        Notification n = buildNotification("notif-1", 1L);
        when(notificationRepository.getByIdOrThrow("notif-1")).thenReturn(n);
        when(notificationRepository.save(any())).thenReturn(n);

        notificationService.markRead(1L, "notif-1");

        verify(notificationRepository).save(n);
    }

    @Test
    void markRead_differentUser_throwsForbidden() {
        Notification n = buildNotification("notif-2", 1L);
        when(notificationRepository.getByIdOrThrow("notif-2")).thenReturn(n);

        assertThatThrownBy(() -> notificationService.markRead(999L, "notif-2"))
                .isInstanceOf(DomainException.class)
                .satisfies(ex -> assertThat(((DomainException) ex).getErrorCode()).isEqualTo(ErrorCode.FORBIDDEN));

        verify(notificationRepository, never()).save(any());
    }

    @Test
    void createNotification_savesEntity() {
        when(notificationRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        notificationService.createNotification(1L, NotificationType.STRONG_MATCH_FOUND, "msg", Map.of());

        verify(notificationRepository).save(any(Notification.class));
    }

    private void setField(Object target, String name, Object value) {
        try {
            Field f = target.getClass().getDeclaredField(name);
            f.setAccessible(true);
            f.set(target, value);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}

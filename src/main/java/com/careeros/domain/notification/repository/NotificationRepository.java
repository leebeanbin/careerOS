package com.careeros.domain.notification.repository;

import com.careeros.domain.notification.entity.Notification;
import com.careeros.global.exception.DomainException;
import com.careeros.global.exception.ErrorCode;

import java.util.List;
import java.util.Optional;

public interface NotificationRepository {
    Notification save(Notification notification);
    Optional<Notification> findById(String id);
    List<Notification> findByUserIdUnreadFirst(Long userId, String lastId, int limit);
    void markAllReadByUserId(Long userId);
    void deleteById(String id);

    default Notification getByIdOrThrow(String id) {
        return findById(id).orElseThrow(
                () -> new DomainException(ErrorCode.NOTIFICATION_NOT_FOUND));
    }
}

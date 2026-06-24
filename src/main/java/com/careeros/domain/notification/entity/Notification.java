package com.careeros.domain.notification.entity;

import com.careeros.global.exception.DomainException;
import com.careeros.global.exception.ErrorCode;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.CompoundIndexes;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;
import java.util.Map;

@Document(collection = "notifications")
@CompoundIndexes({
    @CompoundIndex(name = "userId_read_id", def = "{'userId': 1, 'read': 1, '_id': -1}")
})
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Notification {

    @Id private String id;
    @Indexed private Long userId;
    private NotificationType type;
    private String message;
    private Map<String, String> metadata;
    private boolean read;
    private LocalDateTime createdAt;

    public static Notification of(Long userId, NotificationType type, String message,
                                   Map<String, String> metadata) {
        Notification n = new Notification();
        n.userId = userId;
        n.type = type;
        n.message = message;
        n.metadata = metadata;
        n.read = false;
        n.createdAt = LocalDateTime.now();
        return n;
    }

    public void markRead() {
        this.read = true;
    }

    public void assertOwnership(Long requestUserId) {
        if (!this.userId.equals(requestUserId)) {
            throw new DomainException(ErrorCode.FORBIDDEN);
        }
    }
}

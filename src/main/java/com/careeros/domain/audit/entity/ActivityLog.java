package com.careeros.domain.audit.entity;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;

@Document(collection = "activity_logs")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ActivityLog {

    @Id private String id;
    @Indexed private Long userId;
    private String action;
    private String resourceType;
    private String resourceId;
    @Indexed(expireAfterSeconds = 7776000) // 90 days
    private LocalDateTime createdAt;

    public static ActivityLog of(Long userId, String action, String resourceType, String resourceId) {
        ActivityLog log = new ActivityLog();
        log.userId = userId;
        log.action = action;
        log.resourceType = resourceType;
        log.resourceId = resourceId;
        log.createdAt = LocalDateTime.now();
        return log;
    }
}

package com.careeros.domain.audit.service;

import com.careeros.domain.audit.entity.AiCallHistory;
import com.careeros.domain.audit.entity.ActivityLog;

public interface AuditService {
    void recordAiCall(AiCallHistory history);
    void recordActivity(Long userId, String action, String resourceType, String resourceId);
}

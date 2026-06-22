package com.careeros.domain.audit.service;

import com.careeros.domain.audit.entity.AiCallHistory;
import com.careeros.domain.audit.entity.ActivityLog;
import com.careeros.domain.audit.repository.ActivityLogRepository;
import com.careeros.domain.audit.repository.AiCallHistoryRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuditServiceImpl implements AuditService {

    private final AiCallHistoryRepository aiCallHistoryRepository;
    private final ActivityLogRepository activityLogRepository;

    @Override
    public void recordAiCall(AiCallHistory history) {
        try {
            aiCallHistoryRepository.save(history);
        } catch (Exception e) {
            log.error("Failed to persist AI call history: useCase={}", history.getUseCase(), e);
        }
    }

    @Override
    public void recordActivity(Long userId, String action, String resourceType, String resourceId) {
        try {
            activityLogRepository.save(ActivityLog.of(userId, action, resourceType, resourceId));
        } catch (Exception e) {
            log.error("Failed to persist activity log: userId={} action={}", userId, action, e);
        }
    }
}

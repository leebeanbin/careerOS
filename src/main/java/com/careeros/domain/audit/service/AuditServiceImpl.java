package com.careeros.domain.audit.service;

import com.careeros.domain.audit.entity.AiCallHistory;
import com.careeros.domain.audit.entity.ActivityLog;
import com.careeros.domain.audit.repository.ActivityLogRepository;
import com.careeros.domain.audit.repository.AiCallHistoryRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuditServiceImpl implements AuditService {

    private final AiCallHistoryRepository aiCallHistoryRepository;
    private final ActivityLogRepository activityLogRepository;

    @Override
    @CacheEvict(cacheNames = "aiCallStats", allEntries = true)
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

    @Override
    public com.careeros.global.common.CursorResponse<com.careeros.domain.audit.dto.AuditDto.AiCallHistoryResponse> getAiCallHistory(
            com.careeros.domain.audit.dto.AuditSearchQuery query) {
        com.careeros.global.common.CursorRequest cursorRequest = query.cursorRequest();
        String lastId = null;
        String cursor = cursorRequest.cursor();
        if (cursor != null && !cursor.isBlank()) {
            try {
                lastId = com.careeros.global.common.CursorEncoder.decode(cursor).lastId();
            } catch (Exception e) {
                log.debug("Invalid cursor ignored: {}", cursor);
            }
        }

        int fetchSize = cursorRequest.size() + 1;
        java.util.List<AiCallHistory> histories = aiCallHistoryRepository.findWithFilters(
                query.useCase(), query.success(), lastId, fetchSize);

        boolean hasNext = histories.size() > cursorRequest.size();
        java.util.List<AiCallHistory> page = hasNext ? histories.subList(0, cursorRequest.size()) : histories;

        java.util.List<com.careeros.domain.audit.dto.AuditDto.AiCallHistoryResponse> items = page.stream()
                .map(com.careeros.domain.audit.dto.AuditDto.AiCallHistoryResponse::from)
                .toList();

        String nextCursor = hasNext ? com.careeros.global.common.CursorEncoder.encode(page.get(page.size() - 1).getId()) : null;
        return com.careeros.global.common.CursorResponse.of(items, nextCursor);
    }

    @Override
    public com.careeros.domain.audit.dto.AuditDto.AiCallStatsResponse getAiCallStats() {
        return aiCallHistoryRepository.getStats();
    }
}

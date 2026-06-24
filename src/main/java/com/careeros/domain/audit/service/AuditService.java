package com.careeros.domain.audit.service;

import com.careeros.domain.audit.entity.AiCallHistory;
import com.careeros.domain.audit.dto.AuditSearchQuery;
import com.careeros.domain.audit.dto.AuditDto;
import com.careeros.global.common.CursorResponse;

public interface AuditService {
    void recordAiCall(AiCallHistory history);
    void recordActivity(Long userId, String action, String resourceType, String resourceId);
    CursorResponse<AuditDto.AiCallHistoryResponse> getAiCallHistory(AuditSearchQuery query);
    AuditDto.AiCallStatsResponse getAiCallStats();
}

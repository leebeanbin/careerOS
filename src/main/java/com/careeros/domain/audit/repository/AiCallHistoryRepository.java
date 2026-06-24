package com.careeros.domain.audit.repository;

import com.careeros.domain.audit.entity.AiCallHistory;
import com.careeros.domain.audit.dto.AuditDto;

public interface AiCallHistoryRepository {
    AiCallHistory save(AiCallHistory history);
    java.util.List<AiCallHistory> findWithFilters(String useCase, Boolean success, String lastId, int limit);
    AuditDto.AiCallStatsResponse getStats();
}

package com.careeros.domain.audit.repository;

import com.careeros.domain.audit.entity.AiCallHistory;
import com.careeros.domain.audit.dto.AuditDto;

import java.util.List;

public interface AiCallHistoryRepository {
    AiCallHistory save(AiCallHistory history);
    List<AiCallHistory> findWithFilters(String useCase, Boolean success, String lastId, int limit);
    AuditDto.AiCallStatsResponse getStats();
}

package com.careeros.domain.audit.repository;

import com.careeros.domain.audit.entity.AiCallHistory;

public interface AiCallHistoryRepository {
    AiCallHistory save(AiCallHistory history);
}

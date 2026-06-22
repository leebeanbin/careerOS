package com.careeros.domain.audit.repository;

import com.careeros.domain.audit.entity.ActivityLog;

public interface ActivityLogRepository {
    ActivityLog save(ActivityLog log);
}

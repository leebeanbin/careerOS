package com.careeros.domain.audit.repository;

import com.careeros.domain.audit.entity.ActivityLog;
import lombok.RequiredArgsConstructor;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class MongoActivityLogRepository implements ActivityLogRepository {

    private final MongoTemplate mongoTemplate;

    @Override
    public ActivityLog save(ActivityLog log) {
        return mongoTemplate.save(log);
    }
}

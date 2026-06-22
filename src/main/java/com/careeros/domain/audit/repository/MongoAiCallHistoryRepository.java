package com.careeros.domain.audit.repository;

import com.careeros.domain.audit.entity.AiCallHistory;
import lombok.RequiredArgsConstructor;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class MongoAiCallHistoryRepository implements AiCallHistoryRepository {

    private final MongoTemplate mongoTemplate;

    @Override
    public AiCallHistory save(AiCallHistory history) {
        return mongoTemplate.save(history);
    }
}

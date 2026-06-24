package com.careeros.domain.audit.repository;

import com.careeros.domain.audit.entity.AiCallHistory;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.Cacheable;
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

    @Override
    public java.util.List<AiCallHistory> findWithFilters(String useCase, Boolean success, String lastId, int limit) {
        java.util.List<org.springframework.data.mongodb.core.query.Criteria> criteriaList = new java.util.ArrayList<>();

        if (useCase != null && !useCase.isBlank()) {
            criteriaList.add(org.springframework.data.mongodb.core.query.Criteria.where("useCase").is(useCase.trim()));
        }
        if (success != null) {
            criteriaList.add(org.springframework.data.mongodb.core.query.Criteria.where("success").is(success));
        }
        if (lastId != null && !lastId.isBlank()) {
            criteriaList.add(org.springframework.data.mongodb.core.query.Criteria.where("_id").lt(lastId));
        }

        org.springframework.data.mongodb.core.query.Query mongoQuery;
        if (!criteriaList.isEmpty()) {
            org.springframework.data.mongodb.core.query.Criteria combined = 
                    new org.springframework.data.mongodb.core.query.Criteria().andOperator(criteriaList.toArray(new org.springframework.data.mongodb.core.query.Criteria[0]));
            mongoQuery = org.springframework.data.mongodb.core.query.Query.query(combined);
        } else {
            mongoQuery = new org.springframework.data.mongodb.core.query.Query();
        }

        mongoQuery.with(org.springframework.data.domain.Sort.by(org.springframework.data.domain.Sort.Direction.DESC, "_id")).limit(limit);
        return mongoTemplate.find(mongoQuery, AiCallHistory.class);
    }

    @Override
    @Cacheable("aiCallStats")
    public com.careeros.domain.audit.dto.AuditDto.AiCallStatsResponse getStats() {
        org.springframework.data.mongodb.core.aggregation.Aggregation agg = org.springframework.data.mongodb.core.aggregation.Aggregation.newAggregation(
            org.springframework.data.mongodb.core.aggregation.Aggregation.group()
                .count().as("totalCalls")
                .sum(org.springframework.data.mongodb.core.aggregation.ConditionalOperators.when(org.springframework.data.mongodb.core.query.Criteria.where("success").is(true)).then(1).otherwise(0)).as("successfulCalls")
                .sum(org.springframework.data.mongodb.core.aggregation.ConditionalOperators.when(org.springframework.data.mongodb.core.query.Criteria.where("success").is(false)).then(1).otherwise(0)).as("failedCalls")
                .sum("tokensUsed").as("totalTokensUsed")
                .avg("durationMs").as("averageDurationMs")
        );

        org.springframework.data.mongodb.core.aggregation.AggregationResults<org.bson.Document> results = mongoTemplate.aggregate(agg, "ai_call_history", org.bson.Document.class);
        org.bson.Document doc = results.getUniqueMappedResult();
        if (doc == null) {
            return new com.careeros.domain.audit.dto.AuditDto.AiCallStatsResponse(0L, 0L, 0L, 0.0, 0L, 0.0);
        }

        long totalCalls = ((Number) doc.getOrDefault("totalCalls", 0L)).longValue();
        long successfulCalls = ((Number) doc.getOrDefault("successfulCalls", 0L)).longValue();
        long failedCalls = ((Number) doc.getOrDefault("failedCalls", 0L)).longValue();
        double successRate = totalCalls > 0 ? (double) successfulCalls / totalCalls : 0.0;
        long totalTokensUsed = ((Number) doc.getOrDefault("totalTokensUsed", 0L)).longValue();
        double averageDurationMs = ((Number) doc.getOrDefault("averageDurationMs", 0.0)).doubleValue();

        return new com.careeros.domain.audit.dto.AuditDto.AiCallStatsResponse(
                totalCalls,
                successfulCalls,
                failedCalls,
                successRate,
                totalTokensUsed,
                averageDurationMs
        );
    }
}

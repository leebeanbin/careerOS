package com.careeros.domain.audit.repository;

import com.careeros.domain.audit.dto.AuditDto;
import com.careeros.domain.audit.entity.AiCallHistory;
import lombok.RequiredArgsConstructor;
import org.bson.Document;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.aggregation.AggregationResults;
import org.springframework.data.mongodb.core.aggregation.ConditionalOperators;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;

@Repository
@RequiredArgsConstructor
public class MongoAiCallHistoryRepository implements AiCallHistoryRepository {

    private final MongoTemplate mongoTemplate;

    @Override
    public AiCallHistory save(AiCallHistory history) {
        return mongoTemplate.save(history);
    }

    @Override
    public List<AiCallHistory> findWithFilters(String useCase, Boolean success, String lastId, int limit) {
        List<Criteria> criteriaList = new ArrayList<>();

        if (useCase != null && !useCase.isBlank()) {
            criteriaList.add(Criteria.where("useCase").is(useCase.trim()));
        }
        if (success != null) {
            criteriaList.add(Criteria.where("success").is(success));
        }
        if (lastId != null && !lastId.isBlank()) {
            criteriaList.add(Criteria.where("_id").lt(lastId));
        }

        Query mongoQuery = criteriaList.isEmpty()
                ? new Query()
                : Query.query(new Criteria().andOperator(criteriaList.toArray(new Criteria[0])));

        mongoQuery.with(Sort.by(Sort.Direction.DESC, "_id")).limit(limit);
        return mongoTemplate.find(mongoQuery, AiCallHistory.class);
    }

    @Override
    @Cacheable("aiCallStats")
    public AuditDto.AiCallStatsResponse getStats() {
        Aggregation agg = Aggregation.newAggregation(
            Aggregation.group()
                .count().as("totalCalls")
                .sum(ConditionalOperators.when(Criteria.where("success").is(true)).then(1).otherwise(0)).as("successfulCalls")
                .sum(ConditionalOperators.when(Criteria.where("success").is(false)).then(1).otherwise(0)).as("failedCalls")
                .sum("tokensUsed").as("totalTokensUsed")
                .avg("durationMs").as("averageDurationMs")
        );

        AggregationResults<Document> results = mongoTemplate.aggregate(agg, "ai_call_history", Document.class);
        Document doc = results.getUniqueMappedResult();
        if (doc == null) {
            return new AuditDto.AiCallStatsResponse(0L, 0L, 0L, 0.0, 0L, 0.0, java.util.Map.of());
        }

        Aggregation failureAgg = Aggregation.newAggregation(
            Aggregation.match(Criteria.where("success").is(false).and("failureType").ne(null)),
            Aggregation.group("failureType").count().as("count")
        );
        java.util.Map<String, Long> failuresByType = new java.util.LinkedHashMap<>();
        mongoTemplate.aggregate(failureAgg, "ai_call_history", Document.class)
                .getMappedResults()
                .forEach(d -> failuresByType.put(
                        String.valueOf(d.get("_id")), ((Number) d.getOrDefault("count", 0L)).longValue()));

        long totalCalls = ((Number) doc.getOrDefault("totalCalls", 0L)).longValue();
        long successfulCalls = ((Number) doc.getOrDefault("successfulCalls", 0L)).longValue();
        long failedCalls = ((Number) doc.getOrDefault("failedCalls", 0L)).longValue();
        double successRate = totalCalls > 0 ? (double) successfulCalls / totalCalls : 0.0;
        long totalTokensUsed = ((Number) doc.getOrDefault("totalTokensUsed", 0L)).longValue();
        double averageDurationMs = ((Number) doc.getOrDefault("averageDurationMs", 0.0)).doubleValue();

        return new AuditDto.AiCallStatsResponse(
                totalCalls, successfulCalls, failedCalls,
                successRate, totalTokensUsed, averageDurationMs, failuresByType);
    }
}

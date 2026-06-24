package com.careeros.domain.advisor.repository;

import com.careeros.domain.advisor.entity.AdvisorReport;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class MongoAdvisorReportRepository implements AdvisorReportRepository {

    private final MongoTemplate mongoTemplate;

    @Override
    public AdvisorReport save(AdvisorReport report) {
        return mongoTemplate.save(report);
    }

    @Override
    public Optional<AdvisorReport> findById(String id) {
        return Optional.ofNullable(mongoTemplate.findById(id, AdvisorReport.class));
    }

    @Override
    public Optional<AdvisorReport> findLatestByUserId(Long userId) {
        return Optional.ofNullable(mongoTemplate.findOne(
                Query.query(Criteria.where("userId").is(userId))
                        .with(Sort.by(Sort.Direction.DESC, "createdAt"))
                        .limit(1),
                AdvisorReport.class));
    }

    @Override
    public List<AdvisorReport> findByUserIdCursor(Long userId, String lastId, int limit) {
        Criteria criteria = Criteria.where("userId").is(userId);
        if (lastId != null && !lastId.isBlank()) {
            criteria = criteria.and("_id").lt(lastId);
        }
        return mongoTemplate.find(
                Query.query(criteria)
                        .with(Sort.by(Sort.Direction.DESC, "createdAt"))
                        .limit(limit),
                AdvisorReport.class);
    }

    @Override
    public List<AdvisorReport> findByUserIdPaged(Long userId, int page, int size) {
        return mongoTemplate.find(
                Query.query(Criteria.where("userId").is(userId))
                        .with(Sort.by(Sort.Direction.DESC, "createdAt"))
                        .skip((long) page * size)
                        .limit(size),
                AdvisorReport.class);
    }

    @Override
    public long countByUserId(Long userId) {
        return mongoTemplate.count(
                Query.query(Criteria.where("userId").is(userId)),
                AdvisorReport.class);
    }
}

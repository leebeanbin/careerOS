package com.careeros.domain.job.repository;

import com.careeros.domain.job.entity.JobNormalizationStatus;
import com.careeros.domain.job.entity.JobSource;
import com.careeros.domain.job.entity.RawJob;
import lombok.RequiredArgsConstructor;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class MongoRawJobRepository implements RawJobRepository {

    private final MongoTemplate mongoTemplate;

    @Override
    public RawJob save(RawJob rawJob) {
        return mongoTemplate.save(rawJob);
    }

    @Override
    public Optional<RawJob> findById(String id) {
        return Optional.ofNullable(mongoTemplate.findById(id, RawJob.class));
    }

    @Override
    public Optional<RawJob> findBySourceAndSourceJobId(JobSource source, String sourceJobId) {
        return Optional.ofNullable(mongoTemplate.findOne(
                Query.query(Criteria.where("source").is(source).and("sourceJobId").is(sourceJobId)),
                RawJob.class));
    }

    @Override
    public List<RawJob> findByNormalizationStatus(JobNormalizationStatus status) {
        return mongoTemplate.find(
                Query.query(Criteria.where("normalizationStatus").is(status)),
                RawJob.class);
    }
}

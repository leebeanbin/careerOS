package com.careeros.domain.collector.repository;

import com.careeros.domain.collector.entity.JobSourceConfig;
import com.careeros.domain.job.entity.JobSource;
import lombok.RequiredArgsConstructor;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
@RequiredArgsConstructor
public class MongoJobSourceConfigRepository implements JobSourceConfigRepository {

    private final MongoTemplate mongoTemplate;

    @Override
    public JobSourceConfig save(JobSourceConfig config) {
        return mongoTemplate.save(config);
    }

    @Override
    public List<JobSourceConfig> findAll() {
        return mongoTemplate.findAll(JobSourceConfig.class);
    }

    @Override
    public List<JobSourceConfig> findBySourceAndEnabled(JobSource source, boolean enabled) {
        return mongoTemplate.find(
                Query.query(Criteria.where("source").is(source).and("enabled").is(enabled)),
                JobSourceConfig.class);
    }

    @Override
    public List<JobSourceConfig> findAllEnabled() {
        return mongoTemplate.find(
                Query.query(Criteria.where("enabled").is(true)),
                JobSourceConfig.class);
    }
}

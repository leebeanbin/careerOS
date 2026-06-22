package com.careeros.domain.collector.repository;

import com.careeros.domain.collector.entity.CollectionRun;
import com.careeros.domain.job.entity.JobSource;
import lombok.RequiredArgsConstructor;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class MongoCollectionRunRepository implements CollectionRunRepository {

    private final MongoTemplate mongoTemplate;

    @Override
    public CollectionRun save(CollectionRun run) {
        return mongoTemplate.save(run);
    }

    @Override
    public Optional<CollectionRun> findById(String id) {
        return Optional.ofNullable(mongoTemplate.findById(id, CollectionRun.class));
    }

    @Override
    public List<CollectionRun> findBySource(JobSource source) {
        return mongoTemplate.find(
                Query.query(Criteria.where("source").is(source)),
                CollectionRun.class);
    }
}

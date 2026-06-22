package com.careeros.domain.job.repository;

import com.careeros.domain.job.entity.SavedJob;
import lombok.RequiredArgsConstructor;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class MongoSavedJobRepository implements SavedJobRepository {

    private final MongoTemplate mongoTemplate;

    @Override
    public SavedJob save(SavedJob savedJob) {
        return mongoTemplate.save(savedJob);
    }

    @Override
    public Optional<SavedJob> findByUserIdAndJobId(Long userId, String jobId) {
        return Optional.ofNullable(mongoTemplate.findOne(
                Query.query(Criteria.where("userId").is(userId).and("jobId").is(jobId)),
                SavedJob.class));
    }

    @Override
    public List<SavedJob> findByUserId(Long userId) {
        return mongoTemplate.find(
                Query.query(Criteria.where("userId").is(userId)),
                SavedJob.class);
    }

    @Override
    public void delete(SavedJob savedJob) {
        mongoTemplate.remove(savedJob);
    }
}

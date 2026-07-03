package com.careeros.domain.advisor.repository;

import com.careeros.domain.advisor.entity.GapRankerSample;
import lombok.RequiredArgsConstructor;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
@RequiredArgsConstructor
public class MongoGapRankerSampleRepository implements GapRankerSampleRepository {

    private final MongoTemplate mongoTemplate;

    @Override
    public GapRankerSample save(GapRankerSample sample) {
        return mongoTemplate.save(sample);
    }

    @Override
    public List<GapRankerSample> findAllByUserId(Long userId) {
        return mongoTemplate.find(Query.query(Criteria.where("userId").is(userId)), GapRankerSample.class);
    }
}

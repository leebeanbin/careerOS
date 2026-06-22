package com.careeros.domain.job.repository;

import com.careeros.domain.job.entity.ApplyClick;
import lombok.RequiredArgsConstructor;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class MongoApplyClickRepository implements ApplyClickRepository {

    private final MongoTemplate mongoTemplate;

    @Override
    public ApplyClick save(ApplyClick applyClick) {
        return mongoTemplate.save(applyClick);
    }
}

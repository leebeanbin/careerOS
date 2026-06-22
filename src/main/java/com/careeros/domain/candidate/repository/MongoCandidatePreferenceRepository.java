package com.careeros.domain.candidate.repository;

import com.careeros.domain.candidate.entity.CandidatePreference;
import lombok.RequiredArgsConstructor;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class MongoCandidatePreferenceRepository implements CandidatePreferenceRepository {

    private final MongoTemplate mongoTemplate;

    @Override
    public CandidatePreference save(CandidatePreference preference) {
        return mongoTemplate.save(preference);
    }

    @Override
    public Optional<CandidatePreference> findByUserId(Long userId) {
        Query q = Query.query(Criteria.where("userId").is(userId));
        return Optional.ofNullable(mongoTemplate.findOne(q, CandidatePreference.class));
    }
}

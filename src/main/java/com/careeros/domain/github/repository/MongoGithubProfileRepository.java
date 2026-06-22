package com.careeros.domain.github.repository;

import com.careeros.domain.github.entity.GithubProfile;
import lombok.RequiredArgsConstructor;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class MongoGithubProfileRepository implements GithubProfileRepository {

    private final MongoTemplate mongoTemplate;

    @Override
    public GithubProfile save(GithubProfile profile) {
        return mongoTemplate.save(profile);
    }

    @Override
    public Optional<GithubProfile> findByUserId(Long userId) {
        return Optional.ofNullable(mongoTemplate.findOne(
                Query.query(Criteria.where("userId").is(userId)),
                GithubProfile.class));
    }
}

package com.careeros.domain.github.repository;

import com.careeros.domain.github.entity.GithubRepositoryAnalysis;
import lombok.RequiredArgsConstructor;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class MongoGithubRepositoryAnalysisRepository implements GithubRepositoryAnalysisRepository {

    private final MongoTemplate mongoTemplate;

    @Override
    public GithubRepositoryAnalysis save(GithubRepositoryAnalysis analysis) {
        return mongoTemplate.save(analysis);
    }

    @Override
    public List<GithubRepositoryAnalysis> findAllByUserId(Long userId) {
        return mongoTemplate.find(Query.query(Criteria.where("userId").is(userId)), GithubRepositoryAnalysis.class);
    }

    @Override
    public Optional<GithubRepositoryAnalysis> findByUserIdAndGithubRepositoryId(Long userId, String githubRepositoryId) {
        return Optional.ofNullable(mongoTemplate.findOne(
                Query.query(Criteria.where("userId").is(userId).and("githubRepositoryId").is(githubRepositoryId)),
                GithubRepositoryAnalysis.class));
    }
}

package com.careeros.domain.match.repository;

import com.careeros.domain.match.entity.Match;
import com.careeros.domain.match.entity.MatchStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class MongoMatchRepository implements MatchRepository {

    private final MongoTemplate mongoTemplate;

    @Override
    public Match save(Match match) {
        return mongoTemplate.save(match);
    }

    @Override
    public Optional<Match> findById(String id) {
        return Optional.ofNullable(mongoTemplate.findById(id, Match.class));
    }

    @Override
    public Optional<Match> findByUserIdAndJobId(Long userId, String jobId) {
        return Optional.ofNullable(mongoTemplate.findOne(
                Query.query(Criteria.where("userId").is(userId).and("jobId").is(jobId)),
                Match.class));
    }

    @Override
    public List<Match> findByUserId(Long userId) {
        return mongoTemplate.find(
                Query.query(Criteria.where("userId").is(userId))
                        .with(Sort.by(Sort.Direction.DESC, "score")),
                Match.class);
    }

    @Override
    public List<Match> findVisibleByUserId(Long userId) {
        return mongoTemplate.find(
                Query.query(Criteria.where("userId").is(userId).and("hidden").ne(true))
                        .with(Sort.by(Sort.Direction.DESC, "score")),
                Match.class);
    }

    @Override
    public List<Match> findByUserIdAndJobIdIn(Long userId, List<String> jobIds) {
        return mongoTemplate.find(
                Query.query(Criteria.where("userId").is(userId).and("jobId").in(jobIds)),
                Match.class);
    }

    @Override
    public List<Match> findByJobId(String jobId) {
        return mongoTemplate.find(
                Query.query(Criteria.where("jobId").is(jobId)),
                Match.class);
    }

    @Override
    public void markStaleByUserId(Long userId) {
        mongoTemplate.updateMulti(
                Query.query(Criteria.where("userId").is(userId)
                        .and("status").ne(MatchStatus.STALE)),
                new Update().set("status", MatchStatus.STALE).set("updatedAt", LocalDateTime.now()),
                Match.class);
    }

    @Override
    public void markStaleByJobId(String jobId) {
        mongoTemplate.updateMulti(
                Query.query(Criteria.where("jobId").is(jobId)
                        .and("status").ne(MatchStatus.STALE)),
                new Update().set("status", MatchStatus.STALE).set("updatedAt", LocalDateTime.now()),
                Match.class);
    }

    @Override
    public void deleteByJobId(String jobId) {
        mongoTemplate.remove(
                Query.query(Criteria.where("jobId").is(jobId)),
                Match.class);
    }

    @Override
    public int countByUserId(Long userId) {
        return (int) mongoTemplate.count(
                Query.query(Criteria.where("userId").is(userId)),
                Match.class);
    }
}

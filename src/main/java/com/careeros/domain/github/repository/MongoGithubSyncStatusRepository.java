package com.careeros.domain.github.repository;

import com.careeros.domain.github.entity.GithubSyncStatus;
import com.careeros.domain.github.entity.SyncStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class MongoGithubSyncStatusRepository implements GithubSyncStatusRepository {

    private final MongoTemplate mongoTemplate;

    @Override
    public GithubSyncStatus save(GithubSyncStatus status) {
        return mongoTemplate.save(status);
    }

    @Override
    public Optional<GithubSyncStatus> findById(String syncId) {
        return Optional.ofNullable(mongoTemplate.findById(syncId, GithubSyncStatus.class));
    }

    @Override
    public boolean existsActiveByUserId(Long userId) {
        Query query = Query.query(Criteria.where("userId").is(userId)
                .and("status").in(List.of(SyncStatus.QUEUED, SyncStatus.IN_PROGRESS)));
        return mongoTemplate.exists(query, GithubSyncStatus.class);
    }
}

package com.careeros.domain.github.repository;

import com.careeros.domain.github.entity.GithubSyncStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Repository;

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
}

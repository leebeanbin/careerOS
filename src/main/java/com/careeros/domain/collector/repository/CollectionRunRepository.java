package com.careeros.domain.collector.repository;

import com.careeros.domain.collector.entity.CollectionRun;
import com.careeros.domain.job.entity.JobSource;

import java.util.List;
import java.util.Optional;

public interface CollectionRunRepository {
    CollectionRun save(CollectionRun run);
    Optional<CollectionRun> findById(String id);
    List<CollectionRun> findBySource(JobSource source);
    List<CollectionRun> findRecent(int limit);
}

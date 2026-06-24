package com.careeros.domain.job.repository;

import com.careeros.domain.job.entity.SavedJob;

import java.util.List;
import java.util.Optional;

public interface SavedJobRepository {
    SavedJob save(SavedJob savedJob);
    Optional<SavedJob> findByUserIdAndJobId(Long userId, String jobId);
    List<SavedJob> findByUserId(Long userId);
    List<SavedJob> findByUserIdWithCursor(Long userId, String lastId, int size);
    void delete(SavedJob savedJob);
}

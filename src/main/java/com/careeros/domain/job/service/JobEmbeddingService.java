package com.careeros.domain.job.service;

import com.careeros.domain.job.entity.Job;

import java.util.List;

public interface JobEmbeddingService {
    void generateAndStore(String jobId);
    List<Job> findSimilar(String jobId, int limit);
}

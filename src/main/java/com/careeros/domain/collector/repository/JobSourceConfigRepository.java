package com.careeros.domain.collector.repository;

import com.careeros.domain.collector.entity.JobSourceConfig;
import com.careeros.domain.job.entity.JobSource;

import java.util.List;

public interface JobSourceConfigRepository {
    JobSourceConfig save(JobSourceConfig config);
    List<JobSourceConfig> findAll();
    List<JobSourceConfig> findBySourceAndEnabled(JobSource source, boolean enabled);
    List<JobSourceConfig> findAllEnabled();
}

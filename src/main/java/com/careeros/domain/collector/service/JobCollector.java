package com.careeros.domain.collector.service;

import com.careeros.domain.collector.dto.CollectionResult;
import com.careeros.domain.collector.dto.JobCollectionRequest;
import com.careeros.domain.collector.entity.JobSourceConfig;
import com.careeros.domain.job.entity.JobSource;

public interface JobCollector {

    JobSource source();

    boolean supports(JobSourceConfig config);

    CollectionResult collect(JobSourceConfig config, JobCollectionRequest request);
}

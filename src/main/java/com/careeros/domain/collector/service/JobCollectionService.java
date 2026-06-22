package com.careeros.domain.collector.service;

import com.careeros.domain.collector.dto.CollectorDto;
import com.careeros.domain.job.entity.JobSource;

import java.util.List;

public interface JobCollectionService {
    List<CollectorDto.RunResponse> runCollection(List<JobSource> sources, boolean force);
}

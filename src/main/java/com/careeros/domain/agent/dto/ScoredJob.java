package com.careeros.domain.agent.dto;

import com.careeros.domain.job.entity.Job;

public record ScoredJob(Job job, double score) {}

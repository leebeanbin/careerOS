package com.careeros.domain.job.dto;

import com.careeros.domain.job.entity.EmploymentType;
import com.careeros.domain.job.entity.ExperienceLevel;
import com.careeros.domain.job.entity.RemoteType;
import com.careeros.domain.job.entity.RoleCategory;

public record JobSearchQuery(
        String keyword,
        String country,
        RoleCategory roleCategory,
        EmploymentType employmentType,
        RemoteType remoteType,
        ExperienceLevel experienceLevel,
        String source,
        String skill,
        int size,
        Long userId,
        boolean semantic
) {
    public JobSearchQuery(String keyword, String country, RoleCategory roleCategory,
                          EmploymentType employmentType, RemoteType remoteType,
                          ExperienceLevel experienceLevel, String source, String skill, int size) {
        this(keyword, country, roleCategory, employmentType, remoteType, experienceLevel,
                source, skill, size, null, false);
    }

    public JobSearchQuery {
        if (size <= 0 || size > 100) size = 20;
    }
}

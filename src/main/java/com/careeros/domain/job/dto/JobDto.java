package com.careeros.domain.job.dto;

import com.careeros.domain.job.entity.JobStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;
import java.util.List;

public class JobDto {

    public record SearchItem(
            String jobId,
            String title,
            String companyName,
            String country,
            String remoteType,
            String employmentType,
            String source,
            Integer matchScore,
            boolean hasApplyLink,
            LocalDateTime postedAt
    ) {}

    public record DetailResponse(
            String jobId,
            String title,
            CompanyInfo company,
            String description,
            List<SkillItem> requiredSkills,
            List<SkillItem> preferredSkills,
            String country,
            String remoteType,
            String employmentType,
            String experienceLevel,
            String roleCategory,
            String source,
            String applyUrl
    ) {}

    public record CompanyInfo(String name) {}

    public record SkillItem(String skillName, double weight) {}

    public record ApplyClickResponse(String jobId, String applyUrl) {}

    public record AdminJobItem(
            String jobId,
            String title,
            String companyName,
            String country,
            String source,
            String status,
            LocalDateTime postedAt,
            LocalDateTime createdAt
    ) {}

    public record UpdateJobStatusRequest(
            @NotNull JobStatus status
    ) {}

    public record CreateJobRequest(
            @jakarta.validation.constraints.NotBlank String title,
            @jakarta.validation.constraints.NotBlank String companyName,
            String description,
            String applyUrl,
            String country,
            String roleCategory,
            String remoteType,
            String employmentType,
            String experienceLevel
    ) {}
}

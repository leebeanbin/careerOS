package com.careeros.domain.job.entity;

import com.careeros.global.exception.DomainException;
import com.careeros.global.exception.ErrorCode;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Document(collection = "jobs")
@CompoundIndex(name = "source_sourceJobId", def = "{'source': 1, 'sourceJobId': 1}", unique = true)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Job {

    @Id private String id;
    private String rawJobId;
    private JobSource source;
    private String sourceJobId;
    private String sourceUrl;
    private String applyUrl;
    private String title;
    private String companyName;
    private String description;
    private RoleCategory roleCategory;
    @Indexed private String country;
    private RemoteType remoteType;
    private EmploymentType employmentType;
    private ExperienceLevel experienceLevel;
    private List<JobSkill> requiredSkills;
    private List<JobSkill> preferredSkills;
    @Indexed private JobStatus status;
    private String lastSeenRunId;
    private int consecutiveMissingRuns;
    private List<Double> embedding;
    private LocalDateTime postedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public static Job create(String rawJobId, JobSource source, String sourceJobId,
                             String sourceUrl, String applyUrl, String title,
                             String companyName, String description,
                             RoleCategory roleCategory, String country,
                             RemoteType remoteType, EmploymentType employmentType,
                             ExperienceLevel experienceLevel,
                             List<JobSkill> requiredSkills, List<JobSkill> preferredSkills) {
        Job j = new Job();
        j.rawJobId = rawJobId;
        j.source = source;
        j.sourceJobId = sourceJobId;
        j.sourceUrl = sourceUrl;
        j.applyUrl = applyUrl;
        j.title = title;
        j.companyName = companyName;
        j.description = description;
        j.roleCategory = roleCategory != null ? roleCategory : RoleCategory.UNKNOWN;
        j.country = country;
        j.remoteType = remoteType != null ? remoteType : RemoteType.UNKNOWN;
        j.employmentType = employmentType != null ? employmentType : EmploymentType.UNKNOWN;
        j.experienceLevel = experienceLevel != null ? experienceLevel : ExperienceLevel.UNKNOWN;
        j.requiredSkills = requiredSkills != null ? requiredSkills : List.of();
        j.preferredSkills = preferredSkills != null ? preferredSkills : List.of();
        j.status = JobStatus.ACTIVE;
        j.consecutiveMissingRuns = 0;
        j.createdAt = LocalDateTime.now();
        j.updatedAt = LocalDateTime.now();
        return j;
    }

    public static Job createManual(String title, String companyName, String description,
                                    String applyUrl, RoleCategory roleCategory, String country,
                                    RemoteType remoteType, EmploymentType employmentType,
                                    ExperienceLevel experienceLevel,
                                    List<JobSkill> requiredSkills, List<JobSkill> preferredSkills) {
        String sourceJobId = UUID.randomUUID().toString();
        return create(null, JobSource.MANUAL, sourceJobId, null, applyUrl,
                title, companyName, description, roleCategory, country,
                remoteType, employmentType, experienceLevel, requiredSkills, preferredSkills);
    }

    public void expire() {
        if (this.status == JobStatus.EXPIRED) return;
        this.status = JobStatus.EXPIRED;
        this.updatedAt = LocalDateTime.now();
    }

    public void changeStatus(JobStatus status) {
        if (status != null) {
            this.status = status;
            this.updatedAt = LocalDateTime.now();
        }
    }

    public void markSeen(String runId) {
        this.lastSeenRunId = runId;
        this.consecutiveMissingRuns = 0;
        this.updatedAt = LocalDateTime.now();
    }

    public void incrementMissingRuns() {
        this.consecutiveMissingRuns++;
        this.updatedAt = LocalDateTime.now();
    }

    public boolean isActive() {
        return this.status == JobStatus.ACTIVE;
    }

    public boolean hasApplyUrl() {
        return applyUrl != null && !applyUrl.isBlank();
    }

    public void assertActive() {
        if (!isActive()) {
            throw new DomainException(ErrorCode.JOB_NOT_FOUND, "만료된 공고입니다.");
        }
    }

    public void updateEmbedding(List<Double> embedding) {
        this.embedding = embedding;
        this.updatedAt = LocalDateTime.now();
    }

    public boolean hasEmbedding() {
        return embedding != null && !embedding.isEmpty();
    }

    public void updateFromNormalization(RoleCategory roleCategory, RemoteType remoteType,
                                        EmploymentType employmentType, ExperienceLevel experienceLevel,
                                        List<JobSkill> requiredSkills, List<JobSkill> preferredSkills) {
        this.roleCategory = roleCategory != null ? roleCategory : RoleCategory.UNKNOWN;
        this.remoteType = remoteType != null ? remoteType : RemoteType.UNKNOWN;
        this.employmentType = employmentType != null ? employmentType : EmploymentType.UNKNOWN;
        this.experienceLevel = experienceLevel != null ? experienceLevel : ExperienceLevel.UNKNOWN;
        this.requiredSkills = requiredSkills != null ? requiredSkills : List.of();
        this.preferredSkills = preferredSkills != null ? preferredSkills : List.of();
        this.updatedAt = LocalDateTime.now();
    }
}

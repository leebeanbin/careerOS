package com.careeros.domain.job.entity;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;

@Document(collection = "raw_jobs")
@CompoundIndex(name = "source_sourceJobId", def = "{'source': 1, 'sourceJobId': 1}", unique = true)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RawJob {

    @Id private String id;
    private JobSource source;
    private String sourceJobId;
    private String title;
    private String companyName;
    private String description;
    private String country;
    private String remoteType;
    private String employmentType;
    private String sourceUrl;
    private String applyUrl;
    private String rawPayload;
    private String contentHash;
    private LocalDateTime postedAt;
    private LocalDateTime closedAt;
    private JobNormalizationStatus normalizationStatus;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public static RawJob create(JobSource source, String sourceJobId, String title,
                                String companyName, String description, String country,
                                String sourceUrl, String applyUrl, String contentHash,
                                String rawPayload) {
        RawJob r = new RawJob();
        r.source = source;
        r.sourceJobId = sourceJobId;
        r.title = title;
        r.companyName = companyName;
        r.description = description;
        r.country = country;
        r.sourceUrl = sourceUrl;
        r.applyUrl = applyUrl;
        r.contentHash = contentHash;
        r.rawPayload = rawPayload;
        r.normalizationStatus = JobNormalizationStatus.PENDING;
        r.createdAt = LocalDateTime.now();
        r.updatedAt = LocalDateTime.now();
        return r;
    }

    public void updateContent(String title, String companyName, String description,
                              String contentHash, String rawPayload) {
        this.title = title;
        this.companyName = companyName;
        this.description = description;
        this.contentHash = contentHash;
        this.rawPayload = rawPayload;
        this.normalizationStatus = JobNormalizationStatus.PENDING;
        this.updatedAt = LocalDateTime.now();
    }

    public void markNormalizationInProgress() {
        this.normalizationStatus = JobNormalizationStatus.IN_PROGRESS;
        this.updatedAt = LocalDateTime.now();
    }

    public void markNormalized() {
        this.normalizationStatus = JobNormalizationStatus.NORMALIZED;
        this.updatedAt = LocalDateTime.now();
    }

    public void markNormalizationFailed() {
        this.normalizationStatus = JobNormalizationStatus.FAILED;
        this.updatedAt = LocalDateTime.now();
    }

    public boolean isContentChanged(String newContentHash) {
        return !newContentHash.equals(this.contentHash);
    }
}

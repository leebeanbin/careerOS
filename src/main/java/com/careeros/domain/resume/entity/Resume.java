package com.careeros.domain.resume.entity;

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

@Document(collection = "resumes")
@CompoundIndex(name = "userId_active", def = "{'userId': 1, 'active': 1}")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Resume {

    @Id
    private String id;

    @Indexed
    private Long userId;

    private String fileName;
    private String storagePath;
    private long fileSizeBytes;
    private ResumeStatus status;
    private boolean active;
    private String failureReason;   // set when status=FAILED — surfaced in the detail API
    private ResumeAnalysisResult analysisResult;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public static Resume create(Long userId, String fileName, String storagePath, long fileSizeBytes) {
        Resume r = new Resume();
        r.userId = userId;
        r.fileName = fileName;
        r.storagePath = storagePath;
        r.fileSizeBytes = fileSizeBytes;
        r.status = ResumeStatus.UPLOADED;
        r.active = false;
        r.createdAt = LocalDateTime.now();
        r.updatedAt = LocalDateTime.now();
        return r;
    }

    public void startAnalysis() {
        this.status = ResumeStatus.ANALYZING;
        this.updatedAt = LocalDateTime.now();
    }

    public void markAnalyzed(ResumeAnalysisResult result) {
        this.analysisResult = result;
        this.status = ResumeStatus.ANALYZED;
        this.updatedAt = LocalDateTime.now();
    }

    public void markNeedsReview(ResumeAnalysisResult draft) {
        this.analysisResult = draft;
        this.status = ResumeStatus.NEEDS_REVIEW;
        this.updatedAt = LocalDateTime.now();
    }

    public void confirm(ResumeAnalysisResult updated) {
        if (!status.isNeedsReview()) {
            throw new DomainException(ErrorCode.INVALID_RESUME_STATUS,
                    "NEEDS_REVIEW 상태인 이력서만 확정할 수 있습니다. 현재 상태: " + status);
        }
        this.analysisResult = updated;
        this.status = ResumeStatus.ANALYZED;
        this.updatedAt = LocalDateTime.now();
    }

    public void markFailed(String reason) {
        this.status = ResumeStatus.FAILED;
        this.failureReason = reason;
        this.updatedAt = LocalDateTime.now();
    }

    public void activate() {
        if (!status.isAnalyzed()) {
            throw new DomainException(ErrorCode.INVALID_RESUME_STATUS,
                    "분석이 완료된 이력서만 활성화할 수 있습니다. 현재 상태: " + status);
        }
        this.active = true;
        this.updatedAt = LocalDateTime.now();
    }

    public void deactivate() {
        this.active = false;
        this.updatedAt = LocalDateTime.now();
    }

    public void assertOwnership(Long requestUserId) {
        if (!this.userId.equals(requestUserId)) {
            throw new DomainException(ErrorCode.FORBIDDEN);
        }
    }
}

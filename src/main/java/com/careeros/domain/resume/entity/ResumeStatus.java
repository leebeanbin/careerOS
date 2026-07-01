package com.careeros.domain.resume.entity;

public enum ResumeStatus {
    UPLOADED, ANALYZING, NEEDS_REVIEW, ANALYZED, FAILED;

    public boolean isNeedsReview() { return this == NEEDS_REVIEW; }
    public boolean isAnalyzed() { return this == ANALYZED; }
    public boolean isFailed() { return this == FAILED; }
}

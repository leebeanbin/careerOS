package com.careeros.domain.resume.entity;

public enum ResumeStatus {
    UPLOADED, ANALYZING, ANALYZED, FAILED;

    public boolean isAnalyzed() { return this == ANALYZED; }
    public boolean isFailed() { return this == FAILED; }
}

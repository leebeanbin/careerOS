package com.careeros.domain.resume.event;

public record ResumeAnalysisFailedEvent(Long userId, String resumeId, String reason) {}

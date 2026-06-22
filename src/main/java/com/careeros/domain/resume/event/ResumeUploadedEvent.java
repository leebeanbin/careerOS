package com.careeros.domain.resume.event;

public record ResumeUploadedEvent(Long userId, String resumeId, String traceId) {}

package com.careeros.domain.resume.service;

import com.careeros.domain.resume.dto.ResumeDto;

public interface ResumeLayoutReviewService {
    ResumeDto.LayoutReviewResponse review(String resumeId, Long userId);
}

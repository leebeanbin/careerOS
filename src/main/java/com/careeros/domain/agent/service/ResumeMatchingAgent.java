package com.careeros.domain.agent.service;

import com.careeros.domain.agent.dto.ResumeMatchingResult;

public interface ResumeMatchingAgent {
    ResumeMatchingResult match(Long userId);
}

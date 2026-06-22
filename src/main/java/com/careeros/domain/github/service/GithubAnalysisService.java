package com.careeros.domain.github.service;

public interface GithubAnalysisService {
    void runSync(Long userId, String syncId, boolean force);
}

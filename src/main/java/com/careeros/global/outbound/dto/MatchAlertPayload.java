package com.careeros.global.outbound.dto;

import java.util.List;

public record MatchAlertPayload(
        Long userId,
        String jobId,
        String title,
        String companyName,
        double score,
        List<String> matchedSkills,
        List<String> missingSkills,
        String narrative,
        String applyUrl
) {}

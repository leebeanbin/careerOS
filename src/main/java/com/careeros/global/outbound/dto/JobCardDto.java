package com.careeros.global.outbound.dto;

public record JobCardDto(
        String jobId,
        String title,
        String companyName,
        String applyUrl,
        double score,
        java.util.List<String> matchedSkills,
        java.util.List<String> missingSkills
) {}

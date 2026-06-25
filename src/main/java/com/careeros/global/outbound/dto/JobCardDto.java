package com.careeros.global.outbound.dto;

import java.util.List;

public record JobCardDto(
        String jobId,
        String title,
        String companyName,
        String applyUrl,
        double score,
        List<String> matchedSkills,
        List<String> missingSkills,
        String narrative
) {
    public JobCardDto withNarrative(String narrative) {
        return new JobCardDto(jobId, title, companyName, applyUrl, score, matchedSkills, missingSkills, narrative);
    }
}

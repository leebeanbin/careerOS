package com.careeros.global.outbound.dto;

public record JobCardDto(
        String jobId,
        String title,
        String companyName,
        String applyUrl,
        double score,
        java.util.List<String> matchedSkills,
        java.util.List<String> missingSkills,
        String narrative
) {
    public JobCardDto withNarrative(String narrative) {
        return new JobCardDto(jobId, title, companyName, applyUrl, score, matchedSkills, missingSkills, narrative);
    }
}

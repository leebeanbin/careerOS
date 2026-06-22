package com.careeros.domain.job.dto;

import java.util.List;

public record NormalizedJobData(
        String roleCategory,
        String remoteType,
        String employmentType,
        String experienceLevel,
        List<String> requiredSkills,
        List<String> preferredSkills,
        List<String> warnings
) {
    public static NormalizedJobData unknown() {
        return new NormalizedJobData(
                "UNKNOWN", "UNKNOWN", "UNKNOWN", "UNKNOWN",
                List.of(), List.of(), List.of("AI normalization skipped — stub mode")
        );
    }
}

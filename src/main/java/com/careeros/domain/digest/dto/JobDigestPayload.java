package com.careeros.domain.digest.dto;

import java.util.List;

public record JobDigestPayload(
        String digestDate,
        List<UserDigestSection> sections
) {
    public record UserDigestSection(
            Long userId,
            List<JobCardDto> topJobs
    ) {}
}

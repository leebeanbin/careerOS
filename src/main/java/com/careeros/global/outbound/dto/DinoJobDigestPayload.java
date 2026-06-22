package com.careeros.global.outbound.dto;

import java.util.List;

public record DinoJobDigestPayload(
        String digestDate,
        List<UserDigestSection> sections
) {
    public record UserDigestSection(
            Long userId,
            List<JobCardDto> topJobs
    ) {}
}

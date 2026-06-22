package com.careeros.domain.match.dto;

import com.careeros.domain.match.entity.MatchStatus;

import java.time.LocalDateTime;
import java.util.List;

public class MatchDto {

    public record ListItem(
            String matchId,
            String jobId,
            String jobTitle,
            String companyName,
            double score,
            MatchStatus status,
            boolean stale,
            LocalDateTime calculatedAt
    ) {}

    public record DetailResponse(
            String matchId,
            String jobId,
            String jobTitle,
            String companyName,
            double score,
            MatchStatus status,
            boolean stale,
            ScoreBreakdownDto scoreBreakdown,
            ExplanationDto explanation,
            LocalDateTime calculatedAt
    ) {}

    public record ScoreBreakdownDto(
            double skillScore,
            double evidenceScore,
            double roleScore,
            double preferenceScore,
            double freshnessScore,
            double total
    ) {}

    public record ExplanationDto(
            String summary,
            List<String> matchedSkills,
            List<String> missingSkills,
            List<String> preferenceMismatches,
            String generatedBy
    ) {}
}

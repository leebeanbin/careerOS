package com.careeros.domain.match.entity;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ScoreBreakdown {

    private double skillScore;
    private double evidenceScore;
    private double roleScore;
    private double preferenceScore;
    private double freshnessScore;
    private double total;

    public static ScoreBreakdown of(double skillScore, double evidenceScore,
                                    double roleScore, double preferenceScore,
                                    double freshnessScore) {
        ScoreBreakdown b = new ScoreBreakdown();
        b.skillScore = skillScore;
        b.evidenceScore = evidenceScore;
        b.roleScore = roleScore;
        b.preferenceScore = preferenceScore;
        b.freshnessScore = freshnessScore;
        b.total = Math.round(
                (skillScore * 0.45 + evidenceScore * 0.25 + roleScore * 0.15
                        + preferenceScore * 0.10 + freshnessScore * 0.05) * 100.0) / 100.0;
        return b;
    }
}

package com.careeros.domain.advisor.entity;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.List;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SkillGapResult {

    private String skillName;
    private int demandCount;
    private double candidateStrength;
    private String priority;
    private List<String> relatedJobTitles;

    public static SkillGapResult of(String skillName, int demandCount,
                                     double candidateStrength, String priority,
                                     List<String> relatedJobTitles) {
        SkillGapResult result = new SkillGapResult();
        result.skillName = skillName;
        result.demandCount = demandCount;
        result.candidateStrength = candidateStrength;
        result.priority = priority;
        result.relatedJobTitles = relatedJobTitles != null ? relatedJobTitles : List.of();
        return result;
    }
}

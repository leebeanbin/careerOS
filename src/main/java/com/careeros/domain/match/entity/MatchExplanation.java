package com.careeros.domain.match.entity;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.List;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MatchExplanation {

    private String summary;
    private List<String> matchedSkills;
    private List<String> missingSkills;
    private List<String> preferenceMismatches;
    private String generatedBy;

    public static MatchExplanation deterministic(String summary,
                                                  List<String> matchedSkills,
                                                  List<String> missingSkills,
                                                  List<String> preferenceMismatches) {
        MatchExplanation e = new MatchExplanation();
        e.summary = summary;
        e.matchedSkills = matchedSkills != null ? matchedSkills : List.of();
        e.missingSkills = missingSkills != null ? missingSkills : List.of();
        e.preferenceMismatches = preferenceMismatches != null ? preferenceMismatches : List.of();
        e.generatedBy = "TEMPLATE";
        return e;
    }
}

package com.careeros.domain.candidate.entity;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CandidateSkill {

    private String skillName;
    private String taxonomyId;     // null until M2 taxonomy mapping
    private double confidence;     // 0.0 – 1.0
    private EvidenceStrength strength;
    private EvidenceSet evidenceSet;

    public static CandidateSkill of(String skillName, double confidence,
                                    EvidenceStrength strength, EvidenceSet evidenceSet) {
        return withTaxonomy(skillName, null, confidence, strength, evidenceSet);
    }

    public static CandidateSkill withTaxonomy(String skillName, String taxonomyId, double confidence,
                                              EvidenceStrength strength, EvidenceSet evidenceSet) {
        CandidateSkill s = new CandidateSkill();
        s.skillName = skillName;
        s.taxonomyId = taxonomyId;
        s.confidence = confidence;
        s.strength = strength;
        s.evidenceSet = evidenceSet;
        return s;
    }
}

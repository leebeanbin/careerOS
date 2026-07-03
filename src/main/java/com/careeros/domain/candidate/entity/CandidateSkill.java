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
    private int evidenceScore;     // 0–5: resume(1) + github strength bonus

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
        s.evidenceScore = computeScore(evidenceSet);
        return s;
    }

    private static int computeScore(EvidenceSet evidenceSet) {
        if (evidenceSet == null || evidenceSet.getSources() == null || evidenceSet.getSources().isEmpty()) {
            return 0;
        }
        boolean hasResume = false;
        EvidenceStrength bestGithub = null;
        for (SkillEvidence e : evidenceSet.getSources()) {
            if (e.getSource() == EvidenceSource.RESUME) {
                hasResume = true;
            } else if (e.getSource() == EvidenceSource.GITHUB
                    && (bestGithub == null || e.getStrength().ordinal() < bestGithub.ordinal())) {
                bestGithub = e.getStrength();
            }
        }
        int score = hasResume ? 1 : 0;
        if (bestGithub != null) {
            score += switch (bestGithub) {
                case STRONG -> 4;
                case MODERATE -> 2;
                case WEAK -> 1;
            };
        }
        return Math.min(5, score);
    }
}

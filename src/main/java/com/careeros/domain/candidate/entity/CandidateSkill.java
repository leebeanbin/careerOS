package com.careeros.domain.candidate.entity;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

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

    public static CandidateSkill withTaxonomy(String skillName, String taxonomyId, double confidence,
                                              EvidenceStrength strength, EvidenceSet evidenceSet, int evidenceScore) {
        CandidateSkill s = new CandidateSkill();
        s.skillName = skillName;
        s.taxonomyId = taxonomyId;
        s.confidence = confidence;
        s.strength = strength;
        s.evidenceSet = evidenceSet;
        s.evidenceScore = evidenceScore;
        return s;
    }

    private static int computeScore(EvidenceSet evidenceSet) {
        if (evidenceSet == null) return 0;
        var sources = evidenceSet.getSources();
        if (sources == null || sources.isEmpty()) return 0;
        boolean hasResume = sources.stream().anyMatch(e -> e.getSource() == EvidenceSource.RESUME);
        boolean githubStrong = sources.stream()
                .anyMatch(e -> e.getSource() == EvidenceSource.GITHUB && e.getStrength() == EvidenceStrength.STRONG);
        boolean githubMod = sources.stream()
                .anyMatch(e -> e.getSource() == EvidenceSource.GITHUB && e.getStrength() == EvidenceStrength.MODERATE);
        boolean githubWeak = sources.stream()
                .anyMatch(e -> e.getSource() == EvidenceSource.GITHUB && e.getStrength() == EvidenceStrength.WEAK);
        int score = hasResume ? 1 : 0;
        if (githubStrong) score += 4;
        else if (githubMod) score += 2;
        else if (githubWeak) score += 1;
        return Math.min(5, score);
    }
}

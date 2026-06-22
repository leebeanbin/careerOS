package com.careeros.domain.candidate.entity;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SkillEvidence {

    private EvidenceSource source;
    private EvidenceStrength strength;
    private String excerpt;
    private String repositoryName;

    public static SkillEvidence fromResume(String excerpt, EvidenceStrength strength) {
        SkillEvidence e = new SkillEvidence();
        e.source = EvidenceSource.RESUME;
        e.strength = strength;
        e.excerpt = excerpt;
        return e;
    }

    public static SkillEvidence fromGithub(String repositoryName, EvidenceStrength strength) {
        SkillEvidence e = new SkillEvidence();
        e.source = EvidenceSource.GITHUB;
        e.strength = strength;
        e.repositoryName = repositoryName;
        return e;
    }
}

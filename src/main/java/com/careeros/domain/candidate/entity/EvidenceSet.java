package com.careeros.domain.candidate.entity;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class EvidenceSet {

    private List<SkillEvidence> sources = new ArrayList<>();

    public static EvidenceSet of(List<SkillEvidence> sources) {
        EvidenceSet es = new EvidenceSet();
        es.sources = sources != null ? sources : new ArrayList<>();
        return es;
    }

    public EvidenceStrength dominantStrength() {
        return sources.stream()
                .map(SkillEvidence::getStrength)
                .min((a, b) -> a.ordinal() - b.ordinal())
                .orElse(EvidenceStrength.WEAK);
    }
}

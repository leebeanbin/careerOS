package com.careeros.domain.candidate.entity;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.List;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CandidateProject {

    private String name;
    private String description;
    private List<String> skillNames;
    private EvidenceSource source;

    public static CandidateProject of(String name, String description,
                                      List<String> skillNames, EvidenceSource source) {
        CandidateProject p = new CandidateProject();
        p.name = name;
        p.description = description;
        p.skillNames = skillNames != null ? skillNames : List.of();
        p.source = source;
        return p;
    }
}

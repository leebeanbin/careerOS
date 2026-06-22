package com.careeros.domain.job.entity;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.AccessLevel;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class JobSkill {

    private String skillName;
    private double weight;

    public static JobSkill of(String skillName, double weight) {
        JobSkill s = new JobSkill();
        s.skillName = skillName;
        s.weight = weight;
        return s;
    }

    public static JobSkill required(String skillName) {
        return of(skillName, 1.0);
    }
}

package com.careeros.domain.advisor.entity;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SkillGap {

    private String skillName;
    private int priority;
    private String reason;

    public static SkillGap of(String skillName, int priority, String reason) {
        SkillGap g = new SkillGap();
        g.skillName = skillName;
        g.priority = priority;
        g.reason = reason;
        return g;
    }
}

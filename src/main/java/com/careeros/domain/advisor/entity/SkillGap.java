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
    private GapType gapType;

    public static SkillGap of(String skillName, int priority, String reason) {
        return of(skillName, priority, reason, GapType.SKILL_GAP);
    }

    public static SkillGap of(String skillName, int priority, String reason, GapType gapType) {
        SkillGap g = new SkillGap();
        g.skillName = skillName;
        g.priority = priority;
        g.reason = reason;
        g.gapType = gapType;
        return g;
    }

    public GapType getGapTypeOrDefault() {
        return gapType != null ? gapType : GapType.SKILL_GAP;
    }
}

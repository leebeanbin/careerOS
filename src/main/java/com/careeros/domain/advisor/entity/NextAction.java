package com.careeros.domain.advisor.entity;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class NextAction {

    private String priority;
    private String type;
    private String description;
    private String skillName;

    public static NextAction skillGap(String skillName, String description) {
        NextAction a = new NextAction();
        a.priority = "HIGH";
        a.type = "SKILL_GAP";
        a.skillName = skillName;
        a.description = description;
        return a;
    }
}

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

    public static NextAction of(String priority, String type, String description, String skillName) {
        NextAction a = new NextAction();
        a.priority = priority != null ? priority : "MEDIUM";
        a.type = type != null ? type : "GENERAL";
        a.description = description;
        a.skillName = skillName;
        return a;
    }
}

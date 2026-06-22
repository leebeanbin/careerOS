package com.careeros.domain.advisor.entity;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MarketInsight {

    private String insightType;
    private String title;
    private String description;
    private String relatedSkill;

    public static MarketInsight of(String insightType, String title,
                                    String description, String relatedSkill) {
        MarketInsight insight = new MarketInsight();
        insight.insightType = insightType;
        insight.title = title;
        insight.description = description;
        insight.relatedSkill = relatedSkill;
        return insight;
    }
}

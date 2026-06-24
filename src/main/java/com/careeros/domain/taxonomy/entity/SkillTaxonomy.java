package com.careeros.domain.taxonomy.entity;

import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.util.List;

@Document(collection = "skill_taxonomy")
@Getter
@NoArgsConstructor
public class SkillTaxonomy {

    @Id
    private String skillId;
    private String name;
    @Indexed
    private List<String> aliases;
    private String category;
    private List<String> relatedSkills;
    private Double marketDemand;

    public static SkillTaxonomy of(String skillId, String name, List<String> aliases,
                                   String category, List<String> relatedSkills, Double marketDemand) {
        SkillTaxonomy s = new SkillTaxonomy();
        s.skillId = skillId;
        s.name = name;
        s.aliases = aliases != null ? aliases : List.of();
        s.category = category;
        s.relatedSkills = relatedSkills != null ? relatedSkills : List.of();
        s.marketDemand = marketDemand != null ? marketDemand : 0.5;
        return s;
    }
}

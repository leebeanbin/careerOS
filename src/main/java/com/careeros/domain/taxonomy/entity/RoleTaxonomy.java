package com.careeros.domain.taxonomy.entity;

import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.util.List;

@Document(collection = "role_taxonomy")
@Getter
@NoArgsConstructor
public class RoleTaxonomy {

    @Id
    private String roleCategoryId;
    private String name;
    private List<String> coreSkills;
    private List<String> commonSkills;
    private List<String> relatedRoles;

    public static RoleTaxonomy of(String roleCategoryId, String name,
                                   List<String> coreSkills, List<String> commonSkills,
                                   List<String> relatedRoles) {
        RoleTaxonomy r = new RoleTaxonomy();
        r.roleCategoryId = roleCategoryId;
        r.name = name;
        r.coreSkills = coreSkills != null ? coreSkills : List.of();
        r.commonSkills = commonSkills != null ? commonSkills : List.of();
        r.relatedRoles = relatedRoles != null ? relatedRoles : List.of();
        return r;
    }
}

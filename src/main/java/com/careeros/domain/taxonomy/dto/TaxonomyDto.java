package com.careeros.domain.taxonomy.dto;

import com.careeros.domain.taxonomy.entity.RoleTaxonomy;
import com.careeros.domain.taxonomy.entity.SkillTaxonomy;

public class TaxonomyDto {

    public record SkillItem(
            String skillId,
            String name,
            String category
    ) {
        public static SkillItem from(SkillTaxonomy s) {
            return new SkillItem(s.getSkillId(), s.getName(), s.getCategory());
        }
    }

    public record RoleCategoryItem(
            String roleCategoryId,
            String name
    ) {
        public static RoleCategoryItem from(RoleTaxonomy r) {
            return new RoleCategoryItem(r.getRoleCategoryId(), r.getName());
        }
    }
}

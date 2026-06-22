package com.careeros.domain.taxonomy.service;

import com.careeros.domain.taxonomy.dto.TaxonomyDto;
import com.careeros.domain.taxonomy.entity.SkillTaxonomy;

import java.util.List;
import java.util.Optional;

public interface TaxonomyService {
    List<TaxonomyDto.SkillItem> listSkills();
    List<TaxonomyDto.RoleCategoryItem> listRoles();
    Optional<SkillTaxonomy> findSkillByAlias(String rawName);
}

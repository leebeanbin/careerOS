package com.careeros.domain.taxonomy.repository;

import com.careeros.domain.taxonomy.entity.SkillTaxonomy;

import java.util.List;
import java.util.Optional;

public interface SkillTaxonomyRepository {
    List<SkillTaxonomy> findAll();
    Optional<SkillTaxonomy> findByAliasIgnoreCase(String alias);
}

package com.careeros.domain.taxonomy.repository;

import com.careeros.domain.taxonomy.entity.RoleTaxonomy;

import java.util.List;

public interface RoleTaxonomyRepository {
    List<RoleTaxonomy> findAll();
}

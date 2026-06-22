package com.careeros.domain.taxonomy.repository;

import com.careeros.domain.taxonomy.entity.RoleTaxonomy;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface MongoRoleTaxonomyRepository extends MongoRepository<RoleTaxonomy, String>, RoleTaxonomyRepository {}

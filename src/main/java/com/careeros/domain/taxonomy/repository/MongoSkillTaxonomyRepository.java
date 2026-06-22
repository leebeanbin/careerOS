package com.careeros.domain.taxonomy.repository;

import com.careeros.domain.taxonomy.entity.SkillTaxonomy;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;

import java.util.Optional;

public interface MongoSkillTaxonomyRepository extends MongoRepository<SkillTaxonomy, String>, SkillTaxonomyRepository {
    @Override
    @Query("{ 'aliases': { $regex: ?0, $options: 'i' } }")
    Optional<SkillTaxonomy> findByAliasIgnoreCase(String alias);
}

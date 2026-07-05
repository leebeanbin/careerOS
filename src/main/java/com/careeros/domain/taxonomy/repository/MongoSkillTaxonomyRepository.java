package com.careeros.domain.taxonomy.repository;

import com.careeros.domain.taxonomy.entity.SkillTaxonomy;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

@Repository
@RequiredArgsConstructor
public class MongoSkillTaxonomyRepository implements SkillTaxonomyRepository {

    private final MongoTemplate mongoTemplate;

    @Override
    public List<SkillTaxonomy> findAll() {
        return mongoTemplate.findAll(SkillTaxonomy.class);
    }

    // used by DataInitializer's one-time seed check — not part of the port interface
    public long count() {
        return mongoTemplate.estimatedCount(SkillTaxonomy.class);
    }

    public List<SkillTaxonomy> saveAll(List<SkillTaxonomy> skills) {
        return skills.stream().map(mongoTemplate::save).toList();
    }

    // Anchored + Pattern.quote'd exact match, case-insensitive. The previous
    // @Query("{ 'aliases': { $regex: ?0, $options: 'i' } }") had neither anchors
    // nor escaping: "Java" substring-matched "javascript"'s alias and threw
    // IncorrectResultSizeDataAccessException on the 2-result match; unescaped
    // skill names with regex metacharacters (C++, .NET) would have been broken
    // or thrown PatternSyntaxException. Confirmed live via AdvisorFewShotMemoryService.
    @Override
    @Cacheable("skillTaxonomy")
    public Optional<SkillTaxonomy> findByAliasIgnoreCase(String alias) {
        String exact = "^" + Pattern.quote(alias) + "$";
        return Optional.ofNullable(mongoTemplate.findOne(
                Query.query(Criteria.where("aliases").regex(exact, "i")),
                SkillTaxonomy.class));
    }
}

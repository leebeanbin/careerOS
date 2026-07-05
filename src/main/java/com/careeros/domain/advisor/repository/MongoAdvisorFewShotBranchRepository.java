package com.careeros.domain.advisor.repository;

import com.careeros.domain.advisor.entity.AdvisorFewShotBranch;
import lombok.RequiredArgsConstructor;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class MongoAdvisorFewShotBranchRepository implements AdvisorFewShotBranchRepository {

    private final MongoTemplate mongoTemplate;

    @Override
    public AdvisorFewShotBranch save(AdvisorFewShotBranch branch) {
        return mongoTemplate.save(branch);
    }

    @Override
    public Optional<AdvisorFewShotBranch> findByPrimaryRoleAndSkillCategory(String primaryRole, String skillCategory) {
        return Optional.ofNullable(mongoTemplate.findOne(
                Query.query(Criteria.where("primaryRole").is(primaryRole).and("skillCategory").is(skillCategory)),
                AdvisorFewShotBranch.class));
    }

    @Override
    public List<AdvisorFewShotBranch> findAllByPrimaryRole(String primaryRole) {
        return mongoTemplate.find(
                Query.query(Criteria.where("primaryRole").is(primaryRole)),
                AdvisorFewShotBranch.class);
    }
}

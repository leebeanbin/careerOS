package com.careeros.domain.advisor.repository;

import com.careeros.domain.advisor.entity.AdvisorFewShotBranch;

import java.util.List;
import java.util.Optional;

public interface AdvisorFewShotBranchRepository {
    AdvisorFewShotBranch save(AdvisorFewShotBranch branch);
    Optional<AdvisorFewShotBranch> findByPrimaryRoleAndSkillCategory(String primaryRole, String skillCategory);
    List<AdvisorFewShotBranch> findAllByPrimaryRole(String primaryRole);
}

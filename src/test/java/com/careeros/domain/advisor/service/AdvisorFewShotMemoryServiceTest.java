package com.careeros.domain.advisor.service;

import com.careeros.domain.advisor.entity.AdvisorFewShotBranch;
import com.careeros.domain.advisor.entity.GapType;
import com.careeros.domain.advisor.entity.SkillGap;
import com.careeros.domain.advisor.repository.AdvisorFewShotBranchRepository;
import com.careeros.domain.candidate.entity.CandidateSkill;
import com.careeros.domain.candidate.entity.EvidenceSet;
import com.careeros.domain.candidate.entity.EvidenceStrength;
import com.careeros.domain.taxonomy.entity.SkillTaxonomy;
import com.careeros.domain.taxonomy.repository.SkillTaxonomyRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdvisorFewShotMemoryServiceTest {

    @Mock AdvisorFewShotBranchRepository branchRepository;
    @Mock SkillTaxonomyRepository skillTaxonomyRepository;

    private AdvisorFewShotMemoryService service() {
        return new AdvisorFewShotMemoryService(branchRepository, skillTaxonomyRepository);
    }

    @Test
    void fetchExamplesForRole_flattensAcrossBranches() {
        AdvisorFewShotBranch caching = AdvisorFewShotBranch.empty("BACKEND_ENGINEER", "CACHING");
        caching.offer(new AdvisorFewShotBranch.Example("Redis", "WEAK", 1, "EVIDENCE_GAP", "r", "v1"));
        AdvisorFewShotBranch db = AdvisorFewShotBranch.empty("BACKEND_ENGINEER", "DATABASE");
        db.offer(new AdvisorFewShotBranch.Example("PostgreSQL", "STRONG", 4, "DEPTH_GAP", "r", "v1"));
        when(branchRepository.findAllByPrimaryRole("BACKEND_ENGINEER")).thenReturn(List.of(caching, db));

        List<AdvisorFewShotBranch.Example> examples = service().fetchExamplesForRole("BACKEND_ENGINEER");

        assertThat(examples).hasSize(2);
    }

    @Test
    void recordConfirmedExamples_onlyAgreedLabelsRecorded() {
        SkillGap agreed = SkillGap.of("Redis", 1, "no proof", GapType.EVIDENCE_GAP);
        SkillGap disagreed = SkillGap.of("Kafka", 1, "llm guess", GapType.SKILL_GAP);
        Map<String, GapType> ruleGaps = Map.of(
                "redis", GapType.EVIDENCE_GAP,   // agrees with LLM
                "kafka", GapType.MARKET_GAP);    // disagrees with LLM

        CandidateSkill redisSkill = CandidateSkill.of("Redis", 0.7, EvidenceStrength.WEAK, EvidenceSet.of(List.of()));
        when(skillTaxonomyRepository.findByAliasIgnoreCase("Redis"))
                .thenReturn(Optional.of(SkillTaxonomy.of("skill_redis", "Redis", List.of("redis"), "CACHING", List.of(), 0.5)));
        when(branchRepository.findByPrimaryRoleAndSkillCategory("BACKEND_ENGINEER", "CACHING"))
                .thenReturn(Optional.empty());

        service().recordConfirmedExamples("BACKEND_ENGINEER", List.of(redisSkill),
                List.of(agreed, disagreed), ruleGaps);

        verify(branchRepository, times(1)).save(any());
        verify(skillTaxonomyRepository, never()).findByAliasIgnoreCase("Kafka");
    }
}

package com.careeros.domain.advisor.service;

import com.careeros.domain.advisor.entity.AdvisorFewShotBranch;
import com.careeros.domain.advisor.entity.GapType;
import com.careeros.domain.advisor.entity.SkillGap;
import com.careeros.domain.advisor.repository.AdvisorFewShotBranchRepository;
import com.careeros.domain.candidate.entity.CandidateSkill;
import com.careeros.domain.taxonomy.repository.SkillTaxonomyRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * Branch-scoped few-shot memory for gapType classification (see
 * docs/decision-log/DL-003-branch-scoped-few-shot-memory.md). Branch key is
 * (primaryRole, skillCategory); each branch keeps at most one representative
 * example per distinct gapType (AdvisorFewShotBranch.offer()).
 *
 * ponytail: read/write can race under concurrent report generation for the
 * same role — a lost update just means one confirmed example doesn't get
 * recorded this time. Best-effort accumulation, same tolerance as
 * GapRankerSample; not worth a distributed lock for this.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class AdvisorFewShotMemoryService {

    // total examples injected into one prompt, regardless of how many category
    // branches a role has accumulated — keeps the few-shot block bounded
    private static final int MAX_EXAMPLES_PER_PROMPT = 8;

    private final AdvisorFewShotBranchRepository branchRepository;
    private final SkillTaxonomyRepository skillTaxonomyRepository;

    public List<AdvisorFewShotBranch.Example> fetchExamplesForRole(String primaryRole) {
        if (primaryRole == null) return List.of();
        try {
            return branchRepository.findAllByPrimaryRole(primaryRole).stream()
                    .flatMap(b -> b.getExamples().stream())
                    .limit(MAX_EXAMPLES_PER_PROMPT)
                    .toList();
        } catch (Exception e) {
            log.warn("Few-shot memory fetch failed (report unaffected): {}", e.getMessage());
            return List.of();
        }
    }

    /** Only records examples where the LLM's gapType agreed with the deterministic
     *  rule classification — an unconfirmed (disagreeing) judgment isn't trustworthy
     *  enough to teach future small-model calls from. */
    public void recordConfirmedExamples(String primaryRole, List<CandidateSkill> candidateSkills,
                                        List<SkillGap> llmGaps, Map<String, GapType> ruleGaps) {
        if (primaryRole == null) return;
        try {
            Map<String, CandidateSkill> skillsByName = candidateSkills.stream()
                    .collect(java.util.stream.Collectors.toMap(
                            s -> s.getSkillName().toLowerCase(), s -> s, (a, b) -> a));

            for (SkillGap gap : llmGaps) {
                GapType rule = ruleGaps.get(gap.getSkillName().toLowerCase());
                if (rule == null || rule != gap.getGapTypeOrDefault()) continue;

                CandidateSkill matched = skillsByName.get(gap.getSkillName().toLowerCase());
                String strength = matched != null ? matched.getStrength().name() : "NONE";
                int evidenceScore = matched != null ? matched.getEvidenceScore() : 0;
                String skillCategory = resolveSkillCategory(gap.getSkillName());

                AdvisorFewShotBranch branch = branchRepository
                        .findByPrimaryRoleAndSkillCategory(primaryRole, skillCategory)
                        .orElseGet(() -> AdvisorFewShotBranch.empty(primaryRole, skillCategory));
                branch.offer(new AdvisorFewShotBranch.Example(gap.getSkillName(), strength, evidenceScore,
                        gap.getGapTypeOrDefault().name(), gap.getReason(), SkillGapAnalyzer.RULE_VERSION));
                branchRepository.save(branch);
            }
        } catch (Exception e) {
            log.warn("Few-shot memory recording failed (report unaffected): {}", e.getMessage());
        }
    }

    private String resolveSkillCategory(String skillName) {
        return skillTaxonomyRepository.findByAliasIgnoreCase(skillName)
                .map(t -> t.getCategory())
                .orElse("UNCATEGORIZED");
    }
}

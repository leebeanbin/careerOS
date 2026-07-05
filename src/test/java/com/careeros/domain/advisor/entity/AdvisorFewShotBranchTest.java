package com.careeros.domain.advisor.entity;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AdvisorFewShotBranchTest {

    @Test
    void offer_distinctGapTypes_allAccepted() {
        AdvisorFewShotBranch branch = AdvisorFewShotBranch.empty("BACKEND_ENGINEER", "CACHING");
        branch.offer(new AdvisorFewShotBranch.Example("Redis", "WEAK", 1, "EVIDENCE_GAP", "no github proof", "v1"));
        branch.offer(new AdvisorFewShotBranch.Example("Memcached", "STRONG", 4, "DEPTH_GAP", "keyword only", "v1"));

        assertThat(branch.getExamples()).hasSize(2);
    }

    @Test
    void offer_sameVersionDuplicateGapType_rejected() {
        AdvisorFewShotBranch branch = AdvisorFewShotBranch.empty("BACKEND_ENGINEER", "CACHING");
        branch.offer(new AdvisorFewShotBranch.Example("Redis", "WEAK", 1, "EVIDENCE_GAP", "reason A", "v1"));
        branch.offer(new AdvisorFewShotBranch.Example("Kafka", "WEAK", 1, "EVIDENCE_GAP", "reason B", "v1"));

        assertThat(branch.getExamples()).hasSize(1);
        assertThat(branch.getExamples().get(0).skillName()).isEqualTo("Redis");
    }

    @Test
    void offer_atCapacity_rejectsNewGapType() {
        AdvisorFewShotBranch branch = AdvisorFewShotBranch.empty("BACKEND_ENGINEER", "CACHING");
        branch.offer(new AdvisorFewShotBranch.Example("s1", "WEAK", 1, "SKILL_GAP", "r", "v1"));
        branch.offer(new AdvisorFewShotBranch.Example("s2", "WEAK", 1, "EVIDENCE_GAP", "r", "v1"));
        branch.offer(new AdvisorFewShotBranch.Example("s3", "WEAK", 1, "DEPTH_GAP", "r", "v1"));
        branch.offer(new AdvisorFewShotBranch.Example("s4", "WEAK", 1, "MARKET_GAP", "r", "v1"));
        branch.offer(new AdvisorFewShotBranch.Example("s5", "WEAK", 1, "ROLE_FIT_GAP", "r", "v1"));

        assertThat(branch.getExamples()).hasSize(AdvisorFewShotBranch.MAX_EXAMPLES);
    }

    @Test
    void offer_olderRuleVersionOccupant_replacedByNewerVersion() {
        AdvisorFewShotBranch branch = AdvisorFewShotBranch.empty("BACKEND_ENGINEER", "CACHING");
        branch.offer(new AdvisorFewShotBranch.Example("Redis", "WEAK", 1, "EVIDENCE_GAP", "old rule reasoning", "v1"));

        branch.offer(new AdvisorFewShotBranch.Example("Kafka", "MODERATE", 2, "EVIDENCE_GAP", "new rule reasoning", "v2"));

        assertThat(branch.getExamples()).hasSize(1);
        assertThat(branch.getExamples().get(0).skillName()).isEqualTo("Kafka");
        assertThat(branch.getExamples().get(0).ruleVersion()).isEqualTo("v2");
    }
}

package com.careeros.domain.advisor.entity;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AdvisorFewShotBranchTest {

    @Test
    void offer_distinctGapTypes_allAccepted() {
        AdvisorFewShotBranch branch = AdvisorFewShotBranch.empty("BACKEND_ENGINEER", "CACHING");
        branch.offer(new AdvisorFewShotBranch.Example("Redis", "WEAK", 1, "EVIDENCE_GAP", "no github proof"));
        branch.offer(new AdvisorFewShotBranch.Example("Memcached", "STRONG", 4, "DEPTH_GAP", "keyword only"));

        assertThat(branch.getExamples()).hasSize(2);
    }

    @Test
    void offer_duplicateGapType_rejected() {
        AdvisorFewShotBranch branch = AdvisorFewShotBranch.empty("BACKEND_ENGINEER", "CACHING");
        branch.offer(new AdvisorFewShotBranch.Example("Redis", "WEAK", 1, "EVIDENCE_GAP", "reason A"));
        branch.offer(new AdvisorFewShotBranch.Example("Kafka", "WEAK", 1, "EVIDENCE_GAP", "reason B"));

        assertThat(branch.getExamples()).hasSize(1);
        assertThat(branch.getExamples().get(0).skillName()).isEqualTo("Redis");
    }

    @Test
    void offer_atCapacity_rejectsNewGapType() {
        AdvisorFewShotBranch branch = AdvisorFewShotBranch.empty("BACKEND_ENGINEER", "CACHING");
        branch.offer(new AdvisorFewShotBranch.Example("s1", "WEAK", 1, "SKILL_GAP", "r"));
        branch.offer(new AdvisorFewShotBranch.Example("s2", "WEAK", 1, "EVIDENCE_GAP", "r"));
        branch.offer(new AdvisorFewShotBranch.Example("s3", "WEAK", 1, "DEPTH_GAP", "r"));
        branch.offer(new AdvisorFewShotBranch.Example("s4", "WEAK", 1, "MARKET_GAP", "r"));
        branch.offer(new AdvisorFewShotBranch.Example("s5", "WEAK", 1, "ROLE_FIT_GAP", "r"));

        assertThat(branch.getExamples()).hasSize(AdvisorFewShotBranch.MAX_EXAMPLES);
    }
}

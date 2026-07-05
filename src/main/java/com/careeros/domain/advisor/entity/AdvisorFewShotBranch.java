package com.careeros.domain.advisor.entity;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Branch-scoped few-shot memory for small-model gapType accuracy (see
 * docs/decision-log/DL-003-branch-scoped-few-shot-memory.md).
 *
 * One document per (primaryRole, skillCategory) branch, capped at
 * {@link #MAX_EXAMPLES} confirmed examples. Retrieval is a single indexed
 * lookup on the compound key — no flat scan, no unbounded growth.
 */
@Document(collection = "advisor_few_shot_branches")
@CompoundIndex(name = "role_category", def = "{'primaryRole': 1, 'skillCategory': 1}", unique = true)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AdvisorFewShotBranch {

    public static final int MAX_EXAMPLES = 4;

    @Id private String id;
    private String primaryRole;
    private String skillCategory;
    private List<Example> examples;
    private LocalDateTime updatedAt;

    public record Example(String skillName, String strength, int evidenceScore,
                          String gapType, String reason, String ruleVersion) {}

    public static AdvisorFewShotBranch empty(String primaryRole, String skillCategory) {
        AdvisorFewShotBranch b = new AdvisorFewShotBranch();
        b.primaryRole = primaryRole;
        b.skillCategory = skillCategory;
        b.examples = new ArrayList<>();
        b.updatedAt = LocalDateTime.now();
        return b;
    }

    /**
     * Insert a newly confirmed example (DL-003 eviction policy): one representative
     * example PER distinct gapType, up to MAX_EXAMPLES — so a full branch shows up to
     * 4 *different* classification outcomes (a diverse coreset), not 4 near-duplicate
     * examples of the same outcome.
     *
     * A gapType slot is replaced — not just left alone — when its occupant was
     * confirmed under an older SkillGapAnalyzer.RULE_VERSION than the candidate's:
     * the occupant was validated against classification logic that no longer exists,
     * so it's stale rather than "still useful." Same-version occupants are kept
     * (this is NOT a recency/FIFO policy — see DL-003). A same-version duplicate or
     * a full branch with no stale occupant for this gapType declines the insert.
     */
    public void offer(Example candidate) {
        Example existing = examples.stream()
                .filter(e -> e.gapType().equals(candidate.gapType()))
                .findFirst().orElse(null);
        if (existing != null) {
            if (existing.ruleVersion().equals(candidate.ruleVersion())) return;
            examples.remove(existing);
            examples.add(candidate);
            updatedAt = LocalDateTime.now();
            return;
        }
        if (examples.size() >= MAX_EXAMPLES) return;
        examples.add(candidate);
        updatedAt = LocalDateTime.now();
    }
}

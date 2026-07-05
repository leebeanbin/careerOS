package com.careeros.domain.advisor.entity;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Training sample for the future GapRanker model (design doc v2):
 * input = candidate profile + top jobs, label = gap classification the LLM produced.
 * Accumulated on every AI report; exported later as a fine-tuning/classification dataset.
 */
@Document(collection = "gap_ranker_samples")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class GapRankerSample {

    @Id private String id;
    @Indexed private Long userId;
    private String reportId;
    private String candidateProfileJson;  // exact model input — opaque by design, for reproducibility
    private String topJobsJson;           // exact model input — opaque by design, for reproducibility
    private List<GapLabel> labels;        // model output

    // Denormalized query fields: candidateProfileJson/topJobsJson are write-once,
    // read-never-queried blobs (the point is exact reproducibility of what the LLM
    // saw) — stratifying a training/eval set by role or finding disagreement samples
    // would otherwise mean deserializing every document in application code. These
    // are computed once at write time so dataset curation is a plain indexed query.
    @Indexed private String primaryRole;
    @Indexed private boolean hasDisagreement;

    private LocalDateTime createdAt;

    /** ruleGapType: deterministic SkillGapAnalyzer's classification for the same skill
     *  (null when the rule pass didn't flag it) — lets training compare LLM vs rule labels. */
    public record GapLabel(String skillName, String gapType, int priority, String ruleGapType) {}

    public static GapRankerSample of(Long userId, String reportId,
                                     String candidateProfileJson, String topJobsJson,
                                     String primaryRole, List<GapLabel> labels) {
        GapRankerSample s = new GapRankerSample();
        s.userId = userId;
        s.reportId = reportId;
        s.candidateProfileJson = candidateProfileJson;
        s.topJobsJson = topJobsJson;
        s.primaryRole = primaryRole;
        s.labels = labels != null ? labels : List.of();
        s.hasDisagreement = s.labels.stream()
                .anyMatch(l -> l.ruleGapType() != null && !l.ruleGapType().equals(l.gapType()));
        s.createdAt = LocalDateTime.now();
        return s;
    }
}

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
    private String candidateProfileJson;  // model input
    private String topJobsJson;           // model input
    private List<GapLabel> labels;        // model output
    private LocalDateTime createdAt;

    /** ruleGapType: deterministic SkillGapAnalyzer's classification for the same skill
     *  (null when the rule pass didn't flag it) — lets training compare LLM vs rule labels. */
    public record GapLabel(String skillName, String gapType, int priority, String ruleGapType) {}

    public static GapRankerSample of(Long userId, String reportId,
                                     String candidateProfileJson, String topJobsJson,
                                     List<GapLabel> labels) {
        GapRankerSample s = new GapRankerSample();
        s.userId = userId;
        s.reportId = reportId;
        s.candidateProfileJson = candidateProfileJson;
        s.topJobsJson = topJobsJson;
        s.labels = labels != null ? labels : List.of();
        s.createdAt = LocalDateTime.now();
        return s;
    }
}

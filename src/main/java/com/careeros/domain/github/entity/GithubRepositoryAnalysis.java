package com.careeros.domain.github.entity;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import com.careeros.domain.candidate.entity.EvidenceStrength;
import com.careeros.global.common.EnumUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Document(collection = "github_repository_analyses")
@CompoundIndex(name = "userId_repoId", def = "{'userId': 1, 'githubRepositoryId': 1}", unique = true)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class GithubRepositoryAnalysis {

    @Id private String id;
    @Indexed private Long userId;
    private String githubRepositoryId;
    private String name;
    private String fullName;
    private boolean included;
    private AnalysisStatus analysisStatus;
    private List<String> skills;
    private Map<String, String> skillStrengths;  // skillName → EvidenceStrength.name()
    private List<RubricScore> rubricScores;      // LLM judge output (Layer B)
    private String contentHash;
    private LocalDateTime analyzedAt;

    public record RubricScore(String category, int score, String reason) {}

    public static GithubRepositoryAnalysis create(Long userId, String githubRepositoryId,
                                                  String name, String fullName) {
        GithubRepositoryAnalysis r = new GithubRepositoryAnalysis();
        r.userId = userId;
        r.githubRepositoryId = githubRepositoryId;
        r.name = name;
        r.fullName = fullName;
        r.included = true;
        r.analysisStatus = AnalysisStatus.PENDING;
        return r;
    }

    public void markAnalyzed(Map<String, EvidenceStrength> strengthBySkill, String contentHash) {
        this.skills = List.copyOf(strengthBySkill.keySet());
        this.skillStrengths = strengthBySkill.entrySet().stream()
                .collect(Collectors.toMap(Map.Entry::getKey, e -> e.getValue().name()));
        this.contentHash = contentHash;
        this.analysisStatus = AnalysisStatus.ANALYZED;
        this.analyzedAt = LocalDateTime.now();
    }

    /** null = judge did not run / failed (unknown); empty list = judged, nothing scorable. */
    public void applyRubric(List<RubricScore> rubricScores) {
        this.rubricScores = rubricScores;
    }

    public EvidenceStrength getStrengthFor(String skillName) {
        if (skillStrengths == null) return EvidenceStrength.MODERATE;
        return EnumUtils.parse(EvidenceStrength.class, skillStrengths.get(skillName), EvidenceStrength.MODERATE);
    }

    public void markSkipped() {
        this.analysisStatus = AnalysisStatus.SKIPPED;
    }

    public void markFailed() {
        this.analysisStatus = AnalysisStatus.FAILED;
    }

    public void setIncluded(boolean included) {
        this.included = included;
    }

    public boolean isUnchanged(String newContentHash) {
        return contentHash != null && contentHash.equals(newContentHash);
    }
}

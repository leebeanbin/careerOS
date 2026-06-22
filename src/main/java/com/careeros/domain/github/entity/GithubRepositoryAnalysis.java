package com.careeros.domain.github.entity;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;
import java.util.List;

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
    private String contentHash;
    private LocalDateTime analyzedAt;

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

    public void markAnalyzed(List<String> skills, String contentHash) {
        this.skills = skills;
        this.contentHash = contentHash;
        this.analysisStatus = AnalysisStatus.ANALYZED;
        this.analyzedAt = LocalDateTime.now();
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

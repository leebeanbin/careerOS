package com.careeros.domain.candidate.entity;

import com.careeros.global.exception.DomainException;
import com.careeros.global.exception.ErrorCode;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;
import java.util.List;

@Document(collection = "candidate_graphs")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CandidateGraph {

    @Id
    private String id;

    @Indexed(unique = true)
    private Long userId;

    private int version;
    private GraphStatus status;
    private List<CandidateSkill> skills;
    private List<CandidateProject> projects;
    private List<RoleFitProfile> roleFits;
    private String primaryRoleCategory;
    private List<Double> embedding;
    private String embeddingInputHash;  // skip re-embedding when the input text is unchanged
    private LocalDateTime updatedAt;

    public static CandidateGraph empty(Long userId) {
        CandidateGraph g = new CandidateGraph();
        g.userId = userId;
        g.version = 0;
        g.status = GraphStatus.EMPTY;
        g.skills = List.of();
        g.projects = List.of();
        g.roleFits = List.of();
        g.updatedAt = LocalDateTime.now();
        return g;
    }

    public void applyAnalysis(List<CandidateSkill> skills, List<CandidateProject> projects,
                              List<RoleFitProfile> roleFits, String primaryRoleCategory) {
        this.skills = skills != null ? skills : List.of();
        this.projects = projects != null ? projects : List.of();
        this.roleFits = roleFits != null ? roleFits : List.of();
        this.primaryRoleCategory = primaryRoleCategory;
        this.status = GraphStatus.READY;
        this.version++;
        this.updatedAt = LocalDateTime.now();
    }

    public boolean isEmbeddingCurrent(String inputHash) {
        return embedding != null && !embedding.isEmpty()
                && inputHash != null && inputHash.equals(embeddingInputHash);
    }

    public void updateEmbedding(List<Double> embedding, String inputHash) {
        this.embeddingInputHash = inputHash;
        this.embedding = embedding;
    }

    public boolean hasEmbedding() {
        return embedding != null && !embedding.isEmpty();
    }

    public void assertOwnership(Long requestUserId) {
        if (!this.userId.equals(requestUserId)) {
            throw new DomainException(ErrorCode.FORBIDDEN);
        }
    }
}

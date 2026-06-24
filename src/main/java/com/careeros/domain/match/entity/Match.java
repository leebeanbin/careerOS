package com.careeros.domain.match.entity;

import com.careeros.global.exception.DomainException;
import com.careeros.global.exception.ErrorCode;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.CompoundIndexes;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;

@Document(collection = "matches")
@CompoundIndexes({
    @CompoundIndex(name = "userId_jobId", def = "{'userId': 1, 'jobId': 1}", unique = true),
    @CompoundIndex(name = "userId_score", def = "{'userId': 1, 'score': -1}")
})
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Match {

    @Id private String id;
    @Indexed private Long userId;
    @Indexed private String jobId;
    private int candidateGraphVersion;
    private MatchStatus status;
    private double score;
    private boolean hidden;
    private ScoreBreakdown scoreBreakdown;
    private MatchExplanation explanation;
    private LocalDateTime calculatedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public static Match pending(Long userId, String jobId) {
        Match m = new Match();
        m.userId = userId;
        m.jobId = jobId;
        m.status = MatchStatus.PENDING;
        m.score = 0.0;
        m.createdAt = LocalDateTime.now();
        m.updatedAt = LocalDateTime.now();
        return m;
    }

    public void applyScore(ScoreBreakdown breakdown, MatchExplanation explanation,
                            int graphVersion) {
        this.scoreBreakdown = breakdown;
        this.score = breakdown.getTotal();
        this.explanation = explanation;
        this.candidateGraphVersion = graphVersion;
        this.status = breakdown.getTotal() > 70 ? MatchStatus.STRONG_MATCH : MatchStatus.CALCULATED;
        this.calculatedAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    public void markStale() {
        if (this.status != MatchStatus.STALE) {
            this.status = MatchStatus.STALE;
            this.updatedAt = LocalDateTime.now();
        }
    }

    public void markFailed() {
        this.status = MatchStatus.FAILED;
        this.updatedAt = LocalDateTime.now();
    }

    public boolean isStrongMatch() {
        return this.status == MatchStatus.STRONG_MATCH;
    }

    public boolean isStale() {
        return this.status == MatchStatus.STALE;
    }

    public void hide() {
        this.hidden = true;
        this.updatedAt = LocalDateTime.now();
    }

    public void assertOwnership(Long requestUserId) {
        if (!this.userId.equals(requestUserId)) {
            throw new DomainException(ErrorCode.FORBIDDEN);
        }
    }
}

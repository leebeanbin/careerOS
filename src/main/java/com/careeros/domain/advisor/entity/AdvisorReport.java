package com.careeros.domain.advisor.entity;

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
import java.util.List;

@Document(collection = "advisor_reports")
@CompoundIndexes({
    @CompoundIndex(name = "userId_createdAt", def = "{'userId': 1, 'createdAt': -1}")
})
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AdvisorReport {

    @Id private String id;
    @Indexed private Long userId;
    private String headline;
    private String summary;
    private List<RecommendedJob> recommendedJobs;
    private List<RecommendedJob> applyNowList;
    private List<SkillGap> missingSkills;
    private List<NextAction> nextActions;
    private List<ResumeSuggestion> resumeSuggestions;  // AI-only: rewrite proposals
    private List<RoadmapWeek> learningRoadmap;         // AI-only: 2-4 week plan
    private ReportType reportType;

    public record ResumeSuggestion(String section, String current, String improved, String reason) {}
    public record RoadmapWeek(int week, String focus, List<String> actions) {}
    private ReportStatus status;
    private String triggerReason;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public static AdvisorReport generating(Long userId, String triggerReason) {
        AdvisorReport r = new AdvisorReport();
        r.userId = userId;
        r.triggerReason = triggerReason;
        r.status = ReportStatus.GENERATING;
        r.createdAt = LocalDateTime.now();
        r.updatedAt = LocalDateTime.now();
        return r;
    }

    public void complete(String headline, String summary,
                          List<RecommendedJob> recommendedJobs, List<RecommendedJob> applyNowList,
                          List<SkillGap> missingSkills, List<NextAction> nextActions,
                          ReportType reportType) {
        this.headline = headline;
        this.summary = summary;
        this.recommendedJobs = recommendedJobs != null ? recommendedJobs : List.of();
        this.applyNowList = applyNowList != null ? applyNowList : List.of();
        this.missingSkills = missingSkills != null ? missingSkills : List.of();
        this.nextActions = nextActions != null ? nextActions : List.of();
        this.reportType = reportType;
        this.status = ReportStatus.READY;
        this.updatedAt = LocalDateTime.now();
    }

    /** AI-generated extras — separate from complete() so the rule-based fallback stays unchanged. */
    public void applyGeneration(List<ResumeSuggestion> resumeSuggestions, List<RoadmapWeek> learningRoadmap) {
        this.resumeSuggestions = resumeSuggestions != null ? resumeSuggestions : List.of();
        this.learningRoadmap = learningRoadmap != null ? learningRoadmap : List.of();
    }

    public void fail() {
        this.status = ReportStatus.FAILED;
        this.updatedAt = LocalDateTime.now();
    }

    public void assertOwnership(Long requestUserId) {
        if (!this.userId.equals(requestUserId)) {
            throw new DomainException(ErrorCode.FORBIDDEN);
        }
    }
}

package com.careeros.domain.onboarding.entity;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Document(collection = "onboarding_sessions")
@CompoundIndex(name = "channel_user_uniq", def = "{'channelType': 1, 'channelUserId': 1}", unique = true)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class OnboardingSession {

    @Id
    private String id;

    @Indexed
    private Long userId;

    private ChannelType channelType;
    private String channelUserId;
    private OnboardingState state;
    private String careerGoalText;
    private String resumeId;
    private String githubUsername;
    private List<String> designatedRepos;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public static OnboardingSession create(Long userId, ChannelType channelType, String channelUserId) {
        OnboardingSession s = new OnboardingSession();
        s.userId = userId;
        s.channelType = channelType;
        s.channelUserId = channelUserId;
        s.state = OnboardingState.CAREER_GOAL;
        s.designatedRepos = new ArrayList<>();
        s.createdAt = LocalDateTime.now();
        s.updatedAt = LocalDateTime.now();
        return s;
    }

    public void advanceTo(OnboardingState newState) {
        this.state = newState;
        this.updatedAt = LocalDateTime.now();
    }

    public void setCareerGoalText(String text) {
        this.careerGoalText = text;
        this.updatedAt = LocalDateTime.now();
    }

    public void setResumeId(String resumeId) {
        this.resumeId = resumeId;
        this.updatedAt = LocalDateTime.now();
    }

    public void setGithubUsername(String githubUsername) {
        this.githubUsername = githubUsername;
        this.updatedAt = LocalDateTime.now();
    }

    public void addDesignatedRepo(String repoName) {
        if (designatedRepos == null) designatedRepos = new ArrayList<>();
        if (!designatedRepos.contains(repoName)) designatedRepos.add(repoName);
        this.updatedAt = LocalDateTime.now();
    }
}

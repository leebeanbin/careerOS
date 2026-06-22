package com.careeros.domain.onboarding.repository;

import com.careeros.domain.onboarding.entity.ChannelType;
import com.careeros.domain.onboarding.entity.OnboardingSession;

import java.util.Optional;

public interface OnboardingSessionRepository {
    OnboardingSession save(OnboardingSession session);
    Optional<OnboardingSession> findByChannelTypeAndChannelUserId(ChannelType channelType, String channelUserId);
    Optional<OnboardingSession> findByUserId(Long userId);
    void deleteByUserId(Long userId);
}

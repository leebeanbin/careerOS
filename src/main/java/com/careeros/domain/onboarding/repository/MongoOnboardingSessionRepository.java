package com.careeros.domain.onboarding.repository;

import com.careeros.domain.onboarding.entity.ChannelType;
import com.careeros.domain.onboarding.entity.OnboardingSession;
import lombok.RequiredArgsConstructor;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class MongoOnboardingSessionRepository implements OnboardingSessionRepository {

    private final MongoTemplate mongoTemplate;

    @Override
    public OnboardingSession save(OnboardingSession session) {
        return mongoTemplate.save(session);
    }

    @Override
    public Optional<OnboardingSession> findByChannelTypeAndChannelUserId(ChannelType channelType, String channelUserId) {
        Query q = Query.query(
                Criteria.where("channelType").is(channelType)
                        .and("channelUserId").is(channelUserId));
        return Optional.ofNullable(mongoTemplate.findOne(q, OnboardingSession.class));
    }

    @Override
    public Optional<OnboardingSession> findByUserId(Long userId) {
        Query q = Query.query(Criteria.where("userId").is(userId));
        return Optional.ofNullable(mongoTemplate.findOne(q, OnboardingSession.class));
    }

    @Override
    public void deleteByUserId(Long userId) {
        mongoTemplate.remove(Query.query(Criteria.where("userId").is(userId)), OnboardingSession.class);
    }
}

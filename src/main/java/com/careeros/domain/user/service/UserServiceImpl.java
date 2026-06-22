package com.careeros.domain.user.service;

import com.careeros.domain.user.dto.UserDto;
import com.careeros.domain.user.entity.User;
import com.careeros.domain.user.event.UserDeactivatedEvent;
import com.careeros.domain.user.event.UserUpdatedEvent;
import com.careeros.domain.user.repository.UserRepository;
import com.careeros.global.security.RedisTokenRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
@Slf4j
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final RedisTokenRepository redisTokenRepository;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    public UserDto.ProfileResponse getMe(Long userId) {
        User user = userRepository.getByIdOrThrow(userId);
        return UserDto.ProfileResponse.from(user);
    }

    @Override
    @Transactional
    public UserDto.UpdateResponse updateMe(Long userId, UserDto.UpdateRequest request) {
        User user = userRepository.getByIdOrThrow(userId);
        user.applyPatch(request.name(), null);
        User saved = userRepository.save(user);
        eventPublisher.publishEvent(new UserUpdatedEvent(saved.getId()));
        return UserDto.UpdateResponse.from(saved);
    }

    @Override
    @Transactional
    public void deleteMe(Long userId) {
        User user = userRepository.getByIdOrThrow(userId);
        user.deactivate();
        userRepository.save(user);
        redisTokenRepository.deleteAll(userId);
        eventPublisher.publishEvent(new UserDeactivatedEvent(userId));
    }
}

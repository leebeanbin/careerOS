package com.careeros.domain.user.service;

import com.careeros.domain.user.dto.UserDto;
import com.careeros.domain.user.dto.UserSearchQuery;
import com.careeros.domain.user.entity.User;
import com.careeros.domain.user.event.UserDeactivatedEvent;
import com.careeros.domain.user.event.UserUpdatedEvent;
import com.careeros.domain.user.repository.UserRepository;
import com.careeros.global.common.CursorEncoder;
import com.careeros.domain.user.entity.UserRole;
import com.careeros.domain.user.entity.UserStatus;
import com.careeros.global.common.CursorRequest;
import com.careeros.global.common.CursorResponse;
import com.careeros.global.security.RedisTokenRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static com.careeros.domain.user.dto.UserDto.*;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
@Slf4j
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final RedisTokenRepository redisTokenRepository;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    public ProfileResponse getMe(Long userId) {
        User user = userRepository.getByIdOrThrow(userId);
        return ProfileResponse.from(user);
    }

    @Override
    @Transactional
    public UpdateResponse updateMe(Long userId, UpdateRequest request) {
        User user = userRepository.getByIdOrThrow(userId);
        user.applyPatch(request.name(), request.profileImageUrl());
        User saved = userRepository.save(user);
        eventPublisher.publishEvent(new UserUpdatedEvent(saved.getId()));
        return UpdateResponse.from(saved);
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

    @Override
    public CursorResponse<AdminUserResponse> getUsers(
            UserSearchQuery query) {
        CursorRequest cursorRequest = query.cursorRequest();
        String decoded = CursorEncoder.safeDecodeLastId(cursorRequest.cursor());
        Long lastId = decoded != null ? Long.parseLong(decoded) : null;
        List<User> users = userRepository.searchUsers(query, lastId, cursorRequest.size() + 1);
        return CursorResponse.paginate(users, cursorRequest.size(),
                u -> CursorEncoder.encode(String.valueOf(u.getId())),
                AdminUserResponse::from);
    }

    @Override
    public AdminUserResponse getUser(Long userId) {
        return AdminUserResponse.from(userRepository.getByIdOrThrow(userId));
    }

    @Override
    @Transactional
    public AdminUserResponse updateUserRole(Long userId, UserRole role) {
        User user = userRepository.getByIdOrThrow(userId);
        user.changeRole(role);
        User saved = userRepository.save(user);
        return AdminUserResponse.from(saved);
    }

    @Override
    @Transactional
    public AdminUserResponse updateUserStatus(Long userId, UserStatus status) {
        User user = userRepository.getByIdOrThrow(userId);
        user.changeStatus(status);
        User saved = userRepository.save(user);
        return AdminUserResponse.from(saved);
    }
}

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

    @Override
    public com.careeros.global.common.CursorResponse<UserDto.AdminUserResponse> getUsers(
            com.careeros.domain.user.dto.UserSearchQuery query) {
        com.careeros.global.common.CursorRequest cursorRequest = query.cursorRequest();
        String cursor = cursorRequest.cursor();
        Long lastId = null;
        if (cursor != null && !cursor.isBlank()) {
            try {
                String decoded = com.careeros.global.common.CursorEncoder.decode(cursor).lastId();
                if (decoded != null) {
                    lastId = Long.parseLong(decoded);
                }
            } catch (Exception e) {
                log.debug("Invalid cursor ignored: {}", cursor);
            }
        }

        int fetchSize = cursorRequest.size() + 1;
        java.util.List<User> users = userRepository.searchUsers(query, lastId, fetchSize);

        boolean hasNext = users.size() > cursorRequest.size();
        java.util.List<User> page = hasNext ? users.subList(0, cursorRequest.size()) : users;

        java.util.List<UserDto.AdminUserResponse> items = page.stream()
                .map(UserDto.AdminUserResponse::from)
                .toList();

        String nextCursor = hasNext ? com.careeros.global.common.CursorEncoder.encode(String.valueOf(page.get(page.size() - 1).getId())) : null;
        return com.careeros.global.common.CursorResponse.of(items, nextCursor);
    }

    @Override
    public UserDto.AdminUserResponse getUser(Long userId) {
        return UserDto.AdminUserResponse.from(userRepository.getByIdOrThrow(userId));
    }

    @Override
    @Transactional
    public UserDto.AdminUserResponse updateUserRole(Long userId, com.careeros.domain.user.entity.UserRole role) {
        User user = userRepository.getByIdOrThrow(userId);
        user.changeRole(role);
        User saved = userRepository.save(user);
        return UserDto.AdminUserResponse.from(saved);
    }

    @Override
    @Transactional
    public UserDto.AdminUserResponse updateUserStatus(Long userId, com.careeros.domain.user.entity.UserStatus status) {
        User user = userRepository.getByIdOrThrow(userId);
        user.changeStatus(status);
        User saved = userRepository.save(user);
        return UserDto.AdminUserResponse.from(saved);
    }
}

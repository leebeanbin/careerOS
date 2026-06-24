package com.careeros.domain.user.service;

import com.careeros.domain.user.dto.UserDto;

import static com.careeros.domain.user.dto.UserDto.*;

public interface UserService {
    ProfileResponse getMe(Long userId);
    UpdateResponse updateMe(Long userId, UpdateRequest request);
    void deleteMe(Long userId);
    com.careeros.global.common.CursorResponse<AdminUserResponse> getUsers(
            com.careeros.domain.user.dto.UserSearchQuery query);
    AdminUserResponse getUser(Long userId);
    AdminUserResponse updateUserRole(Long userId, com.careeros.domain.user.entity.UserRole role);
    AdminUserResponse updateUserStatus(Long userId, com.careeros.domain.user.entity.UserStatus status);
}

package com.careeros.domain.user.service;

import com.careeros.domain.user.dto.UserDto;
import com.careeros.domain.user.dto.UserSearchQuery;
import com.careeros.domain.user.entity.UserRole;
import com.careeros.domain.user.entity.UserStatus;
import com.careeros.global.common.CursorResponse;

import static com.careeros.domain.user.dto.UserDto.*;

public interface UserService {
    ProfileResponse getMe(Long userId);
    UpdateResponse updateMe(Long userId, UpdateRequest request);
    void deleteMe(Long userId);
    CursorResponse<AdminUserResponse> getUsers(
            UserSearchQuery query);
    AdminUserResponse getUser(Long userId);
    AdminUserResponse updateUserRole(Long userId, UserRole role);
    AdminUserResponse updateUserStatus(Long userId, UserStatus status);
}

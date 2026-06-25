package com.careeros.domain.user.controller;

import com.careeros.domain.user.dto.UserDto;
import com.careeros.domain.user.dto.UserSearchQuery;
import com.careeros.domain.user.entity.UserRole;
import com.careeros.domain.user.entity.UserStatus;
import com.careeros.domain.user.service.UserService;
import com.careeros.global.common.ApiResponse;
import com.careeros.global.common.CursorResponse;
import com.careeros.global.security.CurrentUser;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import static com.careeros.domain.user.dto.UserDto.*;
import static com.careeros.global.common.ApiResponse.*;
import static org.springframework.http.ResponseEntity.*;

@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<ProfileResponse>> getMe(@CurrentUser Long userId) {
        return ok(success(userService.getMe(userId), "프로필 조회가 완료되었습니다."));
    }

    @PatchMapping("/me")
    public ResponseEntity<ApiResponse<UpdateResponse>> updateMe(
            @CurrentUser Long userId,
            @Valid @RequestBody UpdateRequest request) {
        return ok(success(userService.updateMe(userId, request), "프로필이 수정되었습니다."));
    }

    @DeleteMapping("/me")
    public ResponseEntity<ApiResponse<Void>> deleteMe(@CurrentUser Long userId) {
        userService.deleteMe(userId);
        return ok(success(null, "계정이 비활성화되었습니다."));
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<CursorResponse<AdminUserResponse>>> getUsers(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) UserStatus status,
            @RequestParam(required = false) String cursor,
            @RequestParam(defaultValue = "20") int size) {
        UserSearchQuery query = UserSearchQuery.of(keyword, status, cursor, size);
        return ok(success(userService.getUsers(query), "사용자 목록 조회가 완료되었습니다."));
    }

    @GetMapping("/{userId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<AdminUserResponse>> getUser(@PathVariable Long userId) {
        return ok(success(userService.getUser(userId), "사용자 상세 조회가 완료되었습니다."));
    }

    @PatchMapping("/{userId}/role")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<AdminUserResponse>> updateUserRole(
            @PathVariable Long userId,
            @Valid @RequestBody UpdateRoleRequest request) {
        return ok(success(userService.updateUserRole(userId, request.role()), "사용자 역할이 변경되었습니다."));
    }

    @PatchMapping("/{userId}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<AdminUserResponse>> updateUserStatus(
            @PathVariable Long userId,
            @Valid @RequestBody UpdateStatusRequest request) {
        return ok(success(userService.updateUserStatus(userId, request.status()), "사용자 상태가 변경되었습니다."));
    }
}

package com.careeros.domain.user.controller;

import com.careeros.domain.user.dto.UserDto;
import com.careeros.domain.user.service.UserService;
import com.careeros.global.common.ApiResponse;
import com.careeros.global.security.CurrentUser;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<UserDto.ProfileResponse>> getMe(@CurrentUser Long userId) {
        return ResponseEntity.ok(ApiResponse.success(userService.getMe(userId), "프로필 조회가 완료되었습니다."));
    }

    @PatchMapping("/me")
    public ResponseEntity<ApiResponse<UserDto.UpdateResponse>> updateMe(
            @CurrentUser Long userId,
            @Valid @RequestBody UserDto.UpdateRequest request) {
        return ResponseEntity.ok(ApiResponse.success(userService.updateMe(userId, request), "프로필이 수정되었습니다."));
    }

    @DeleteMapping("/me")
    public ResponseEntity<ApiResponse<Void>> deleteMe(@CurrentUser Long userId) {
        userService.deleteMe(userId);
        return ResponseEntity.ok(ApiResponse.success(null, "계정이 탈퇴 처리되었습니다."));
    }
}

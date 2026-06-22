package com.careeros.domain.notification.controller;

import com.careeros.domain.notification.dto.NotificationDto;
import com.careeros.domain.notification.service.NotificationService;
import com.careeros.global.common.ApiResponse;
import com.careeros.global.security.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;

    @GetMapping
    public ResponseEntity<ApiResponse<NotificationDto.ListResponse>> list(
            @CurrentUser Long userId,
            @RequestParam(required = false) String cursor,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(ApiResponse.success(
                notificationService.list(userId, cursor, size), "알림 목록 조회 성공"));
    }

    @PatchMapping("/{notificationId}/read")
    public ResponseEntity<ApiResponse<Void>> markRead(
            @PathVariable String notificationId, @CurrentUser Long userId) {
        notificationService.markRead(userId, notificationId);
        return ResponseEntity.ok(ApiResponse.success(null, "알림을 읽음 처리했습니다."));
    }
}

package com.careeros.domain.notification.controller;

import com.careeros.domain.notification.dto.NotificationDto;
import com.careeros.domain.notification.service.NotificationService;
import com.careeros.global.common.ApiResponse;
import com.careeros.global.common.CursorRequest;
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
        CursorRequest req = CursorRequest.of(cursor, size);
        return ResponseEntity.ok(ApiResponse.success(
                notificationService.list(userId, req.cursor(), req.size()), "알림 목록 조회 성공"));
    }

    @PatchMapping("/{notificationId}/read")
    public ResponseEntity<ApiResponse<Void>> markRead(
            @PathVariable String notificationId, @CurrentUser Long userId) {
        notificationService.markRead(userId, notificationId);
        return ResponseEntity.ok(ApiResponse.success(null, "알림을 읽음 처리했습니다."));
    }

    @PatchMapping("/read-all")
    public ResponseEntity<ApiResponse<Void>> markAllRead(@CurrentUser Long userId) {
        notificationService.markAllRead(userId);
        return ResponseEntity.ok(ApiResponse.success(null, "모든 알림을 읽음 처리했습니다."));
    }

    @DeleteMapping("/{notificationId}")
    public ResponseEntity<ApiResponse<Void>> delete(
            @PathVariable String notificationId, @CurrentUser Long userId) {
        notificationService.delete(userId, notificationId);
        return ResponseEntity.ok(ApiResponse.success(null, "알림이 삭제되었습니다."));
    }
}

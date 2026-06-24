package com.careeros.domain.notification.controller;

import com.careeros.domain.notification.dto.NotificationDto;
import com.careeros.domain.notification.entity.NotificationType;
import com.careeros.domain.notification.service.NotificationService;
import com.careeros.global.config.SecurityConfig;
import com.careeros.global.exception.DomainException;
import com.careeros.global.exception.ErrorCode;
import com.careeros.global.security.JwtTokenProvider;
import com.careeros.global.security.RedisTokenRepository;
import com.careeros.support.SecurityTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(NotificationController.class)
@Import(SecurityConfig.class)
@TestPropertySource(properties = "app.security.enabled=false")
class NotificationControllerTest {

    @Autowired MockMvc mockMvc;
    @MockBean NotificationService notificationService;
    @MockBean JwtTokenProvider jwtTokenProvider;
    @MockBean RedisTokenRepository redisTokenRepository;

    @Test
    void list_returns200WithNotifications() throws Exception {
        NotificationDto.ListResponse response = new NotificationDto.ListResponse(
                List.of(
                        new NotificationDto.ListItem("notif-1", NotificationType.STRONG_MATCH_FOUND,
                                "새로운 강력 매칭이 발견되었습니다.", Map.of("jobId", "job-1"), false, LocalDateTime.now()),
                        new NotificationDto.ListItem("notif-2", NotificationType.ADVISOR_REPORT_READY,
                                "어드바이저 리포트가 준비되었습니다.", Map.of(), true, LocalDateTime.now())
                ),
                null, false
        );
        when(notificationService.list(1L, null, 20)).thenReturn(response);

        mockMvc.perform(get("/api/v1/notifications")
                        .with(SecurityTestSupport.withUser(1L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.notifications").isArray())
                .andExpect(jsonPath("$.data.notifications.length()").value(2))
                .andExpect(jsonPath("$.data.notifications[0].notificationId").value("notif-1"))
                .andExpect(jsonPath("$.data.notifications[0].type").value("STRONG_MATCH_FOUND"))
                .andExpect(jsonPath("$.data.notifications[0].read").value(false))
                .andExpect(jsonPath("$.data.hasNext").value(false));
    }

    @Test
    void list_withCursorAndSize_passesParams() throws Exception {
        when(notificationService.list(1L, "cursor-abc", 5))
                .thenReturn(new NotificationDto.ListResponse(List.of(), null, false));

        mockMvc.perform(get("/api/v1/notifications")
                        .param("cursor", "cursor-abc")
                        .param("size", "5")
                        .with(SecurityTestSupport.withUser(1L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.notifications").isArray());

        verify(notificationService).list(1L, "cursor-abc", 5);
    }

    @Test
    void list_empty_returnsEmptyList() throws Exception {
        when(notificationService.list(1L, null, 20))
                .thenReturn(new NotificationDto.ListResponse(List.of(), null, false));

        mockMvc.perform(get("/api/v1/notifications")
                        .with(SecurityTestSupport.withUser(1L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.notifications.length()").value(0));
    }

    @Test
    void markRead_success_returns204() throws Exception {
        doNothing().when(notificationService).markRead(1L, "notif-1");

        mockMvc.perform(patch("/api/v1/notifications/notif-1/read")
                        .with(SecurityTestSupport.withUser(1L)))
                .andExpect(status().isNoContent());
    }

    @Test
    void markRead_notFound_returns404() throws Exception {
        doThrow(new DomainException(ErrorCode.NOTIFICATION_NOT_FOUND))
                .when(notificationService).markRead(1L, "missing");

        mockMvc.perform(patch("/api/v1/notifications/missing/read")
                        .with(SecurityTestSupport.withUser(1L)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("N001"));
    }

    @Test
    void markAllRead_returns204() throws Exception {
        doNothing().when(notificationService).markAllRead(1L);

        mockMvc.perform(patch("/api/v1/notifications/read-all")
                        .with(SecurityTestSupport.withUser(1L)))
                .andExpect(status().isNoContent());
    }

    @Test
    void delete_returns204() throws Exception {
        doNothing().when(notificationService).delete(1L, "notif-1");

        mockMvc.perform(delete("/api/v1/notifications/notif-1")
                        .with(SecurityTestSupport.withUser(1L)))
                .andExpect(status().isNoContent());
    }

    @Test
    void delete_notFound_returns404() throws Exception {
        doThrow(new DomainException(ErrorCode.NOTIFICATION_NOT_FOUND))
                .when(notificationService).delete(1L, "missing");

        mockMvc.perform(delete("/api/v1/notifications/missing")
                        .with(SecurityTestSupport.withUser(1L)))
                .andExpect(status().isNotFound());
    }
}

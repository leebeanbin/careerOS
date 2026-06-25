package com.careeros.domain.user.controller;

import com.careeros.domain.user.dto.UserDto;
import com.careeros.domain.user.dto.UserSearchQuery;
import com.careeros.domain.user.entity.UserRole;
import com.careeros.domain.user.entity.UserStatus;
import com.careeros.domain.user.service.UserService;
import com.careeros.global.common.CursorResponse;
import com.careeros.global.config.SecurityConfig;
import com.careeros.global.security.JwtTokenProvider;
import com.careeros.global.security.RedisTokenRepository;
import com.careeros.support.SecurityTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(UserController.class)
@Import(SecurityConfig.class)
@TestPropertySource(properties = "app.security.enabled=false")
class UserControllerTest {

    @Autowired MockMvc mockMvc;
    @MockBean UserService userService;
    @MockBean JwtTokenProvider jwtTokenProvider;
    @MockBean RedisTokenRepository redisTokenRepository;

    @Test
    void getMe_success_returns200() throws Exception {
        when(userService.getMe(1L))
                .thenReturn(new UserDto.ProfileResponse(1L, "user@example.com", "User", null, "ACTIVE", null));

        mockMvc.perform(get("/api/v1/users/me")
                        .with(SecurityTestSupport.withUser(1L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.email").value("user@example.com"));
    }

    @Test
    void patchMe_validName_returns200() throws Exception {
        when(userService.updateMe(eq(1L), any(UserDto.UpdateRequest.class)))
                .thenReturn(new UserDto.UpdateResponse(1L, "새이름"));

        mockMvc.perform(patch("/api/v1/users/me")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"새이름\"}")
                        .with(SecurityTestSupport.withUser(1L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("새이름"));
    }

    @Test
    void patchMe_blankName_returns400() throws Exception {
        mockMvc.perform(patch("/api/v1/users/me")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\"}")
                        .with(SecurityTestSupport.withUser(1L)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void deleteMe_returns200() throws Exception {
        doNothing().when(userService).deleteMe(1L);

        mockMvc.perform(delete("/api/v1/users/me")
                        .with(SecurityTestSupport.withUser(1L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("계정이 비활성화되었습니다."));
    }

    @Test
    void getUsers_asAdmin_returns200() throws Exception {
        when(userService.getUsers(any(UserSearchQuery.class)))
                .thenReturn(new CursorResponse<>(List.of(
                        new UserDto.AdminUserResponse(1L, "user@example.com", "User", "ACTIVE", "USER", null, null)
                ), null, false));

        mockMvc.perform(get("/api/v1/users")
                        .with(SecurityTestSupport.withUser(1L, UserRole.ADMIN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].email").value("user@example.com"));
    }

    @Test
    void getUsers_asUser_returns403() throws Exception {
        mockMvc.perform(get("/api/v1/users")
                        .with(SecurityTestSupport.withUser(1L, UserRole.USER)))
                .andExpect(status().isForbidden());
    }

    @Test
    void updateUserRole_asAdmin_returns200() throws Exception {
        when(userService.updateUserRole(eq(2L), eq(UserRole.ADMIN)))
                .thenReturn(new UserDto.AdminUserResponse(2L, "target@example.com", "Target", "ACTIVE", "ADMIN", null, null));

        mockMvc.perform(patch("/api/v1/users/2/role")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"ADMIN\"}")
                        .with(SecurityTestSupport.withUser(1L, UserRole.ADMIN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.role").value("ADMIN"));
    }

    @Test
    void updateUserRole_asUser_returns403() throws Exception {
        mockMvc.perform(patch("/api/v1/users/2/role")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"ADMIN\"}")
                        .with(SecurityTestSupport.withUser(1L, UserRole.USER)))
                .andExpect(status().isForbidden());
    }

    @Test
    void updateUserStatus_asAdmin_returns200() throws Exception {
        when(userService.updateUserStatus(eq(2L), eq(UserStatus.DEACTIVATED)))
                .thenReturn(new UserDto.AdminUserResponse(2L, "target@example.com", "Target", "DEACTIVATED", "USER", null, null));

        mockMvc.perform(patch("/api/v1/users/2/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"DEACTIVATED\"}")
                        .with(SecurityTestSupport.withUser(1L, UserRole.ADMIN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DEACTIVATED"));
    }

    @Test
    void updateUserStatus_asUser_returns403() throws Exception {
        mockMvc.perform(patch("/api/v1/users/2/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"DEACTIVATED\"}")
                        .with(SecurityTestSupport.withUser(1L, UserRole.USER)))
                .andExpect(status().isForbidden());
    }
}

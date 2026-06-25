package com.careeros.global.exception;

import com.careeros.domain.user.controller.UserController;
import com.careeros.domain.user.dto.UserDto;
import com.careeros.domain.user.service.UserService;
import com.careeros.global.config.SecurityConfig;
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

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(UserController.class)
@Import(SecurityConfig.class)
@TestPropertySource(properties = "app.security.enabled=false")
class GlobalExceptionHandlerTest {

    @Autowired
    MockMvc mockMvc;

    @MockBean
    UserService userService;

    @MockBean
    JwtTokenProvider jwtTokenProvider;

    @MockBean
    RedisTokenRepository redisTokenRepository;

    @Test
    void domainException_returnsMappedErrorCode() throws Exception {
        when(userService.getMe(any()))
                .thenThrow(new DomainException(ErrorCode.RESOURCE_NOT_FOUND));

        mockMvc.perform(get("/api/v1/users/me")
                        .with(SecurityTestSupport.withUser(1L)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value("ERROR"))
                .andExpect(jsonPath("$.code").value("E004"));
    }

    @Test
    void withoutAuth_returns401() throws Exception {
        mockMvc.perform(get("/api/v1/users/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("E002"));
    }

    @Test
    void getMe_returnsOk() throws Exception {
        when(userService.getMe(1L)).thenReturn(
                new UserDto.ProfileResponse(1L, "test@test.com", "홍길동", null, "ACTIVE", LocalDateTime.now())
        );

        mockMvc.perform(get("/api/v1/users/me")
                        .with(SecurityTestSupport.withUser(1L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCESS"))
                .andExpect(jsonPath("$.data.email").value("test@test.com"));
    }
}

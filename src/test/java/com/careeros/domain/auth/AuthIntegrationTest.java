package com.careeros.domain.auth;

import com.careeros.BaseIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class AuthIntegrationTest extends BaseIntegrationTest {

    @Autowired
    MockMvc mockMvc;

    @Test
    void signupAndLogin_returnsTokens() throws Exception {
        // signup
        mockMvc.perform(post("/api/v1/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"test@example.com","password":"password123","name":"홍길동"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("SUCCESS"))
                .andExpect(jsonPath("$.data.email").value("test@example.com"));

        // login
        MvcResult login = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"test@example.com","password":"password123"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andExpect(cookie().exists("refreshToken"))
                .andReturn();

        String refreshToken = login.getResponse().getCookie("refreshToken").getValue();

        // reissue
        mockMvc.perform(post("/api/v1/auth/reissue")
                        .cookie(new jakarta.servlet.http.Cookie("refreshToken", refreshToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andExpect(cookie().exists("refreshToken"));
    }

    @Test
    void signup_duplicateEmail_returns400() throws Exception {
        mockMvc.perform(post("/api/v1/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"dup@example.com","password":"password123","name":"중복유저"}
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"dup@example.com","password":"password123","name":"중복유저2"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("E001"));
    }

    @Test
    void login_wrongPassword_returns401() throws Exception {
        mockMvc.perform(post("/api/v1/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"wrong@example.com","password":"password123","name":"잘못된비번"}
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"wrong@example.com","password":"wrongpassword"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("E002"));
    }

    @Test
    void getMe_afterLogin_returnsProfile() throws Exception {
        mockMvc.perform(post("/api/v1/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"profile@example.com","password":"password123","name":"프로필유저"}
                                """))
                .andExpect(status().isCreated());

        // In test mode (security.enabled=false), X-User-Id header sets the authenticated user.
        // We need the actual userId created during signup. Since this is integration test,
        // let's login to get the userId from the response.
        MvcResult login = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"profile@example.com","password":"password123"}
                                """))
                .andExpect(status().isOk())
                .andReturn();

        // Extract userId from login response
        String body = login.getResponse().getContentAsString();
        // Parse userId using a simple string operation (avoid Jackson dependency in test)
        int idx = body.indexOf("\"userId\":");
        long userId = Long.parseLong(body.substring(idx + 9, body.indexOf(',', idx + 9)).trim());

        mockMvc.perform(get("/api/v1/users/me")
                        .header("X-User-Id", userId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.email").value("profile@example.com"))
                .andExpect(jsonPath("$.data.name").value("프로필유저"));
    }

    @Test
    void patchMe_validName_returnsUpdatedName() throws Exception {
        // signup
        MvcResult signup = mockMvc.perform(post("/api/v1/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"patch@example.com","password":"password123","name":"패치전"}
                                """))
                .andExpect(status().isCreated())
                .andReturn();

        String body = signup.getResponse().getContentAsString();
        int idx = body.indexOf("\"userId\":");
        long userId = Long.parseLong(body.substring(idx + 9, body.indexOf(',', idx + 9)).trim());

        mockMvc.perform(patch("/api/v1/users/me")
                        .header("X-User-Id", userId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"패치후"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("패치후"));
    }

    @Test
    void deleteMe_softDeletes_subsequentGetReturnsDeactivated() throws Exception {
        // signup
        MvcResult signup = mockMvc.perform(post("/api/v1/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"delete@example.com","password":"password123","name":"삭제유저"}
                                """))
                .andExpect(status().isCreated())
                .andReturn();

        String body = signup.getResponse().getContentAsString();
        int idx = body.indexOf("\"userId\":");
        long userId = Long.parseLong(body.substring(idx + 9, body.indexOf(',', idx + 9)).trim());

        // delete
        mockMvc.perform(delete("/api/v1/users/me")
                        .header("X-User-Id", userId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("계정이 비활성화되었습니다."));

        // subsequent GET returns DEACTIVATED
        mockMvc.perform(get("/api/v1/users/me")
                        .header("X-User-Id", userId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DEACTIVATED"));
    }

    @Test
    void logout_thenReissueWithOldToken_returns401() throws Exception {
        mockMvc.perform(post("/api/v1/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"logout@example.com","password":"password123","name":"로그아웃유저"}
                                """))
                .andExpect(status().isCreated());

        MvcResult login = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"logout@example.com","password":"password123"}
                                """))
                .andExpect(status().isOk())
                .andReturn();

        String oldRefreshToken = login.getResponse().getCookie("refreshToken").getValue();
        String body = login.getResponse().getContentAsString();
        int idx = body.indexOf("\"userId\":");
        long userId = Long.parseLong(body.substring(idx + 9, body.indexOf(',', idx + 9)).trim());

        mockMvc.perform(post("/api/v1/auth/logout")
                        .header("X-User-Id", userId))
                .andExpect(status().isOk());

        // 로그아웃 후 구 토큰으로 재발급 시도 → 401
        mockMvc.perform(post("/api/v1/auth/reissue")
                        .cookie(new jakarta.servlet.http.Cookie("refreshToken", oldRefreshToken)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void reissue_withoutCookie_returns401() throws Exception {
        mockMvc.perform(post("/api/v1/auth/reissue"))
                .andExpect(status().isUnauthorized());
    }
}

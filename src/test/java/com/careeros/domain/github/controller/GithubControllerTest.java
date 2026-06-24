package com.careeros.domain.github.controller;

import com.careeros.domain.github.dto.GithubDto;
import com.careeros.domain.github.entity.SyncStatus;
import com.careeros.domain.github.service.GithubService;
import com.careeros.global.config.SecurityConfig;
import com.careeros.global.exception.DomainException;
import com.careeros.global.exception.ErrorCode;
import com.careeros.global.security.JwtTokenProvider;
import com.careeros.global.security.RedisTokenRepository;
import com.careeros.support.SecurityTestSupport;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(GithubController.class)
@Import(SecurityConfig.class)
@TestPropertySource(properties = "app.security.enabled=false")
class GithubControllerTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;

    @MockBean GithubService githubService;
    @MockBean JwtTokenProvider jwtTokenProvider;
    @MockBean RedisTokenRepository redisTokenRepository;

    @Test
    void connect_oauthMode_returns201() throws Exception {
        when(githubService.connectByOAuth(eq(1L), eq("code-abc")))
                .thenReturn(new GithubDto.ConnectResponse("profile-1", "testuser", true));

        String body = objectMapper.writeValueAsString(
                new GithubDto.ConnectRequest("oauth", "code-abc", null));

        mockMvc.perform(post("/api/v1/github/connect")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body)
                        .with(SecurityTestSupport.withUser(1L)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.username").value("testuser"))
                .andExpect(jsonPath("$.data.connectedByOAuth").value(true));
    }

    @Test
    void connect_publicMode_returns201() throws Exception {
        when(githubService.connectByUsername(eq(1L), eq("octocat")))
                .thenReturn(new GithubDto.ConnectResponse("profile-2", "octocat", false));

        String body = objectMapper.writeValueAsString(
                new GithubDto.ConnectRequest("public", null, "octocat"));

        mockMvc.perform(post("/api/v1/github/connect")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body)
                        .with(SecurityTestSupport.withUser(1L)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.connectedByOAuth").value(false));
    }

    @Test
    void connect_invalidMode_returns400() throws Exception {
        String body = objectMapper.writeValueAsString(
                new GithubDto.ConnectRequest("unknown", null, null));

        mockMvc.perform(post("/api/v1/github/connect")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body)
                        .with(SecurityTestSupport.withUser(1L)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void disconnect_returns204() throws Exception {
        mockMvc.perform(delete("/api/v1/github/connect")
                        .with(SecurityTestSupport.withUser(1L)))
                .andExpect(status().isNoContent());
    }

    @Test
    void disconnect_notConnected_returns404() throws Exception {
        doThrow(new DomainException(ErrorCode.GITHUB_NOT_CONNECTED))
                .when(githubService).disconnect(1L);

        mockMvc.perform(delete("/api/v1/github/connect")
                        .with(SecurityTestSupport.withUser(1L)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("G001"));
    }

    @Test
    void startSync_returns202() throws Exception {
        when(githubService.startSync(eq(1L), anyBoolean()))
                .thenReturn(new GithubDto.SyncResponse("sync-1", SyncStatus.QUEUED));

        mockMvc.perform(post("/api/v1/github/sync")
                        .with(SecurityTestSupport.withUser(1L)))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.data.syncId").value("sync-1"))
                .andExpect(jsonPath("$.data.status").value("QUEUED"));
    }

    @Test
    void getSyncStatus_returns200() throws Exception {
        when(githubService.getSyncStatus(eq(1L), eq("sync-1")))
                .thenReturn(new GithubDto.SyncStatusResponse(
                        "sync-1", SyncStatus.COMPLETED, 5, 2, 0, 1,
                        LocalDateTime.now(), LocalDateTime.now()));

        mockMvc.perform(get("/api/v1/github/sync/sync-1")
                        .with(SecurityTestSupport.withUser(1L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.analyzedCount").value(5))
                .andExpect(jsonPath("$.data.status").value("COMPLETED"));
    }

    @Test
    void listRepositories_returns200() throws Exception {
        when(githubService.listRepositories(1L))
                .thenReturn(new GithubDto.RepositoryListResponse(List.of(
                        new GithubDto.RepositoryItem("42", "my-repo", "user/my-repo",
                                true, "ANALYZED", List.of("Spring Boot", "Gradle"))
                )));

        mockMvc.perform(get("/api/v1/github/repositories")
                        .with(SecurityTestSupport.withUser(1L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].name").value("my-repo"))
                .andExpect(jsonPath("$.data.items[0].skills[0]").value("Spring Boot"));
    }

    @Test
    void updateRepository_returns200() throws Exception {
        when(githubService.updateRepository(eq(1L), eq("42"), eq(false)))
                .thenReturn(new GithubDto.RepositoryUpdateResponse("42", false));

        String body = objectMapper.writeValueAsString(new GithubDto.RepositoryUpdateRequest(false));

        mockMvc.perform(patch("/api/v1/github/repositories/42")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body)
                        .with(SecurityTestSupport.withUser(1L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.included").value(false));
    }
}

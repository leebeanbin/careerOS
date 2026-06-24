package com.careeros.domain.match.controller;

import com.careeros.domain.match.dto.MatchDto;
import com.careeros.domain.match.entity.MatchStatus;
import com.careeros.domain.match.service.MatchService;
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

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(MatchController.class)
@Import(SecurityConfig.class)
@TestPropertySource(properties = "app.security.enabled=false")
class MatchControllerTest {

    @Autowired MockMvc mockMvc;
    @MockBean MatchService matchService;
    @MockBean JwtTokenProvider jwtTokenProvider;
    @MockBean RedisTokenRepository redisTokenRepository;

    @Test
    void listMatches_returns200WithItems() throws Exception {
        List<MatchDto.ListItem> items = List.of(
                new MatchDto.ListItem("match-1", "job-1", "Backend Engineer", "Corp",
                        85.0, MatchStatus.CALCULATED, false, LocalDateTime.now()),
                new MatchDto.ListItem("match-2", "job-2", "DevOps Engineer", "Acme",
                        72.5, MatchStatus.CALCULATED, false, LocalDateTime.now())
        );
        when(matchService.listMatches(1L)).thenReturn(items);

        mockMvc.perform(get("/api/v1/matches")
                        .with(SecurityTestSupport.withUser(1L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isArray())
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[0].matchId").value("match-1"))
                .andExpect(jsonPath("$.data[0].score").value(85.0))
                .andExpect(jsonPath("$.data[1].jobTitle").value("DevOps Engineer"));
    }

    @Test
    void listMatches_empty_returnsEmptyArray() throws Exception {
        when(matchService.listMatches(1L)).thenReturn(List.of());

        mockMvc.perform(get("/api/v1/matches")
                        .with(SecurityTestSupport.withUser(1L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isArray())
                .andExpect(jsonPath("$.data.length()").value(0));
    }

    @Test
    void getMatch_found_returns200() throws Exception {
        MatchDto.DetailResponse detail = new MatchDto.DetailResponse(
                "match-1", "job-1", "Backend Engineer", "Corp",
                85.0, MatchStatus.CALCULATED, false,
                new MatchDto.ScoreBreakdownDto(40.0, 20.0, 10.0, 10.0, 5.0, 85.0),
                new MatchDto.ExplanationDto(
                        "Strong Java match", List.of("Java", "Spring Boot"),
                        List.of("Kubernetes"), List.of(), "RULE_BASED"),
                LocalDateTime.now()
        );
        when(matchService.getMatch("match-1", 1L)).thenReturn(detail);

        mockMvc.perform(get("/api/v1/matches/match-1")
                        .with(SecurityTestSupport.withUser(1L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.matchId").value("match-1"))
                .andExpect(jsonPath("$.data.score").value(85.0))
                .andExpect(jsonPath("$.data.scoreBreakdown.skillScore").value(40.0))
                .andExpect(jsonPath("$.data.explanation.matchedSkills[0]").value("Java"))
                .andExpect(jsonPath("$.data.explanation.missingSkills[0]").value("Kubernetes"));
    }

    @Test
    void getMatch_notFound_returns404() throws Exception {
        when(matchService.getMatch(eq("missing"), any()))
                .thenThrow(new DomainException(ErrorCode.MATCH_NOT_FOUND));

        mockMvc.perform(get("/api/v1/matches/missing")
                        .with(SecurityTestSupport.withUser(1L)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("M001"));
    }

    @Test
    void hideMatch_returns204() throws Exception {
        doNothing().when(matchService).hideMatch("match-1", 1L);

        mockMvc.perform(patch("/api/v1/matches/match-1/hide")
                        .with(SecurityTestSupport.withUser(1L)))
                .andExpect(status().isNoContent());
    }

    @Test
    void hideMatch_otherUser_returns403() throws Exception {
        doThrow(new DomainException(ErrorCode.FORBIDDEN))
                .when(matchService).hideMatch("match-1", 1L);

        mockMvc.perform(patch("/api/v1/matches/match-1/hide")
                        .with(SecurityTestSupport.withUser(1L)))
                .andExpect(status().isForbidden());
    }
}

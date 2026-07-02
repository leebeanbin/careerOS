package com.careeros.domain.candidate.controller;

import com.careeros.domain.candidate.dto.CandidateDto;
import com.careeros.domain.candidate.entity.GraphStatus;
import com.careeros.domain.candidate.service.CandidateService;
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

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(CandidateController.class)
@Import(SecurityConfig.class)
@TestPropertySource(properties = "app.security.enabled=false")
class CandidateControllerTest {

    @Autowired MockMvc mockMvc;
    @MockBean CandidateService candidateService;
    @MockBean JwtTokenProvider jwtTokenProvider;
    @MockBean RedisTokenRepository redisTokenRepository;

    @Test
    void getGraph_returns200() throws Exception {
        when(candidateService.getGraph(1L))
                .thenReturn(new CandidateDto.GraphResponse(
                        "graph-1", 3, GraphStatus.READY,
                        List.of(new CandidateDto.SkillItem("Java", 0.85, "STRONG", 5)),
                        "Backend"));

        mockMvc.perform(get("/api/v1/candidates/me/graph")
                        .with(SecurityTestSupport.withUser(1L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.candidateGraphId").value("graph-1"))
                .andExpect(jsonPath("$.data.version").value(3))
                .andExpect(jsonPath("$.data.status").value("READY"))
                .andExpect(jsonPath("$.data.skills[0].skillName").value("Java"))
                .andExpect(jsonPath("$.data.skills[0].evidenceScore").value(5))
                .andExpect(jsonPath("$.data.primaryRoleCategory").value("Backend"));
    }

    @Test
    void getPreferences_returns200() throws Exception {
        when(candidateService.getPreferences(1L))
                .thenReturn(new CandidateDto.PreferenceResponse(
                        List.of("KR"), List.of("FULL_TIME"), List.of("HYBRID"),
                        List.of("Backend"), LocalDateTime.now()));

        mockMvc.perform(get("/api/v1/candidates/me/preferences")
                        .with(SecurityTestSupport.withUser(1L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.countries[0]").value("KR"))
                .andExpect(jsonPath("$.data.employmentTypes[0]").value("FULL_TIME"));
    }

    @Test
    void updatePreferences_returns200() throws Exception {
        when(candidateService.updatePreferences(eq(1L), any(CandidateDto.PreferenceRequest.class)))
                .thenReturn(new CandidateDto.PreferenceResponse(
                        List.of("KR", "US"), List.of("FULL_TIME"), List.of("REMOTE"),
                        List.of("Backend"), LocalDateTime.now()));

        mockMvc.perform(patch("/api/v1/candidates/me/preferences")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"countries":["KR","US"],"employmentTypes":["FULL_TIME"],
                                 "remoteTypes":["REMOTE"],"roleCategories":["Backend"]}
                                """)
                        .with(SecurityTestSupport.withUser(1L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.countries.length()").value(2))
                .andExpect(jsonPath("$.data.remoteTypes[0]").value("REMOTE"));
    }
}

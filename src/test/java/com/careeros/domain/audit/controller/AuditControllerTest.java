package com.careeros.domain.audit.controller;

import com.careeros.domain.audit.dto.AuditDto;
import com.careeros.domain.audit.dto.AuditSearchQuery;
import com.careeros.domain.audit.service.AuditService;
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
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AuditController.class)
@Import(SecurityConfig.class)
@TestPropertySource(properties = "app.security.enabled=false")
class AuditControllerTest {

    @Autowired MockMvc mockMvc;
    @MockBean AuditService auditService;
    @MockBean JwtTokenProvider jwtTokenProvider;
    @MockBean RedisTokenRepository redisTokenRepository;

    @Test
    void getAiCallHistory_asAdmin_returns200() throws Exception {
        when(auditService.getAiCallHistory(any(AuditSearchQuery.class)))
                .thenReturn(new CursorResponse<>(List.of(
                        new AuditDto.AiCallHistoryResponse("id-1", "match-job", "gpt-4", true, null, 150, 200, LocalDateTime.now())
                ), null, false));

        mockMvc.perform(get("/api/v1/admin/ai-calls")
                        .with(SecurityTestSupport.withUser(1L, com.careeros.domain.user.entity.UserRole.ADMIN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].id").value("id-1"))
                .andExpect(jsonPath("$.data.items[0].useCase").value("match-job"));
    }

    @Test
    void getAiCallHistory_asUser_returns403() throws Exception {
        mockMvc.perform(get("/api/v1/admin/ai-calls")
                        .with(SecurityTestSupport.withUser(1L, com.careeros.domain.user.entity.UserRole.USER)))
                .andExpect(status().isForbidden());
    }

    @Test
    void getAiCallStats_asAdmin_returns200() throws Exception {
        when(auditService.getAiCallStats())
                .thenReturn(new AuditDto.AiCallStatsResponse(10, 8, 2, 0.8, 1500, 250.5, java.util.Map.of()));

        mockMvc.perform(get("/api/v1/admin/ai-calls/stats")
                        .with(SecurityTestSupport.withUser(1L, com.careeros.domain.user.entity.UserRole.ADMIN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalCalls").value(10))
                .andExpect(jsonPath("$.data.successRate").value(0.8));
    }

    @Test
    void getAiCallStats_asUser_returns403() throws Exception {
        mockMvc.perform(get("/api/v1/admin/ai-calls/stats")
                        .with(SecurityTestSupport.withUser(1L, com.careeros.domain.user.entity.UserRole.USER)))
                .andExpect(status().isForbidden());
    }
}

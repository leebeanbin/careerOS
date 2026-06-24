package com.careeros.domain.taxonomy.controller;

import com.careeros.domain.taxonomy.dto.TaxonomyDto;
import com.careeros.domain.taxonomy.service.TaxonomyService;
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

import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(TaxonomyController.class)
@Import(SecurityConfig.class)
@TestPropertySource(properties = "app.security.enabled=false")
class TaxonomyControllerTest {

    @Autowired MockMvc mockMvc;
    @MockBean TaxonomyService taxonomyService;
    @MockBean JwtTokenProvider jwtTokenProvider;
    @MockBean RedisTokenRepository redisTokenRepository;

    @Test
    void listSkills_returns200WithSkillList() throws Exception {
        when(taxonomyService.listSkills()).thenReturn(List.of(
                new TaxonomyDto.SkillItem("skill_java", "Java", "LANGUAGE"),
                new TaxonomyDto.SkillItem("skill_spring_boot", "Spring Boot", "BACKEND_FRAMEWORK")
        ));

        mockMvc.perform(get("/api/v1/taxonomy/skills")
                        .with(SecurityTestSupport.withUser(1L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[0].skillId").value("skill_java"))
                .andExpect(jsonPath("$.data[0].name").value("Java"))
                .andExpect(jsonPath("$.data[1].skillId").value("skill_spring_boot"));
    }

    @Test
    void listRoles_returns200WithRoleList() throws Exception {
        when(taxonomyService.listRoles()).thenReturn(List.of(
                new TaxonomyDto.RoleCategoryItem("role_backend_engineer", "Backend Engineer")
        ));

        mockMvc.perform(get("/api/v1/taxonomy/roles")
                        .with(SecurityTestSupport.withUser(1L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].roleCategoryId").value("role_backend_engineer"))
                .andExpect(jsonPath("$.data[0].name").value("Backend Engineer"));
    }

    @Test
    void listSkills_emptyTaxonomy_returnsEmptyArray() throws Exception {
        when(taxonomyService.listSkills()).thenReturn(List.of());

        mockMvc.perform(get("/api/v1/taxonomy/skills")
                        .with(SecurityTestSupport.withUser(1L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(0));
    }
}

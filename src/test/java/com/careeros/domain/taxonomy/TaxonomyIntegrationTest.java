package com.careeros.domain.taxonomy;

import com.careeros.BaseIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class TaxonomyIntegrationTest extends BaseIntegrationTest {

    @Autowired
    MockMvc mockMvc;

    @Test
    void getSkills_returnsSeedData() throws Exception {
        mockMvc.perform(get("/api/v1/taxonomy/skills"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCESS"))
                .andExpect(jsonPath("$.data").isArray())
                .andExpect(jsonPath("$.data.length()").value(32));
    }

    @Test
    void getRoles_returnsSeedData() throws Exception {
        mockMvc.perform(get("/api/v1/taxonomy/roles"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCESS"))
                .andExpect(jsonPath("$.data").isArray())
                .andExpect(jsonPath("$.data.length()").value(10));
    }
}

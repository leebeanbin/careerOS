package com.careeros.domain.candidate.service;

import com.careeros.domain.candidate.entity.EvidenceSource;
import com.careeros.domain.candidate.entity.EvidenceStrength;
import com.careeros.domain.candidate.entity.CandidateSkill;
import com.careeros.domain.resume.entity.ResumeAnalysisResult;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class SkillProfileBuilderTest {

    final SkillProfileBuilder builder = new SkillProfileBuilder();

    @Test
    void build_knownSkill_setsTaxonomyId() {
        Map<String, String> aliasToId = Map.of("java", "java-001");

        List<CandidateSkill> skills = builder.build(ResumeAnalysisResult.stub(), aliasToId);

        CandidateSkill java = skills.stream().filter(s -> "Java".equals(s.getSkillName())).findFirst().orElseThrow();
        assertThat(java.getTaxonomyId()).isEqualTo("java-001");
        CandidateSkill springBoot = skills.stream().filter(s -> "Spring Boot".equals(s.getSkillName())).findFirst().orElseThrow();
        assertThat(springBoot.getTaxonomyId()).isNull();
    }

    @Test
    void build_allSkills_createResumeSourceEvidence() {
        List<CandidateSkill> skills = builder.build(ResumeAnalysisResult.stub(), Map.of());

        assertThat(skills).isNotEmpty();
        skills.forEach(skill -> {
            var evidences = skill.getEvidenceSet().getSources();
            assertThat(evidences).hasSize(1);
            assertThat(evidences.get(0).getSource()).isEqualTo(EvidenceSource.RESUME);
            assertThat(evidences.get(0).getStrength()).isEqualTo(EvidenceStrength.MODERATE);
        });
    }

    @Test
    void build_skillFoundInWorkExperience_includesCompanyExcerpt() {
        List<CandidateSkill> skills = builder.build(ResumeAnalysisResult.stub(), Map.of());

        // stub() WorkExperience has "스텁 컴퍼니" with skills ["Java", "Spring"]
        CandidateSkill java = skills.stream().filter(s -> "Java".equals(s.getSkillName())).findFirst().orElseThrow();
        String excerpt = java.getEvidenceSet().getSources().get(0).getExcerpt();
        assertThat(excerpt).contains("스텁 컴퍼니");
    }

    @Test
    void build_nullResult_returnsEmpty() {
        assertThat(builder.build(null, Map.of())).isEmpty();
    }
}

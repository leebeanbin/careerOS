package com.careeros.domain.candidate.service;

import com.careeros.domain.candidate.entity.EvidenceSource;
import com.careeros.domain.candidate.entity.EvidenceStrength;
import com.careeros.domain.candidate.entity.CandidateSkill;
import com.careeros.domain.resume.entity.ResumeAnalysisResult;
import com.careeros.domain.taxonomy.entity.SkillTaxonomy;
import com.careeros.domain.taxonomy.repository.MongoSkillTaxonomyRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SkillProfileBuilderTest {

    @Mock MongoSkillTaxonomyRepository skillTaxonomyRepository;
    @InjectMocks SkillProfileBuilder builder;

    @Test
    void build_knownSkill_setsTaxonomyId() {
        SkillTaxonomy javaTaxonomy = SkillTaxonomy.of("java-001", "Java",
                List.of("Java", "java"), "backend", List.of(), 0.9);
        when(skillTaxonomyRepository.findByAliasIgnoreCase("Java")).thenReturn(Optional.of(javaTaxonomy));
        when(skillTaxonomyRepository.findByAliasIgnoreCase("Spring Boot")).thenReturn(Optional.empty());
        when(skillTaxonomyRepository.findByAliasIgnoreCase("PostgreSQL")).thenReturn(Optional.empty());

        List<CandidateSkill> skills = builder.build(ResumeAnalysisResult.stub());

        CandidateSkill java = skills.stream().filter(s -> "Java".equals(s.getSkillName())).findFirst().orElseThrow();
        assertThat(java.getTaxonomyId()).isEqualTo("java-001");
        CandidateSkill springBoot = skills.stream().filter(s -> "Spring Boot".equals(s.getSkillName())).findFirst().orElseThrow();
        assertThat(springBoot.getTaxonomyId()).isNull();
    }

    @Test
    void build_allSkills_createResumeSourceEvidence() {
        when(skillTaxonomyRepository.findByAliasIgnoreCase(any())).thenReturn(Optional.empty());

        List<CandidateSkill> skills = builder.build(ResumeAnalysisResult.stub());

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
        when(skillTaxonomyRepository.findByAliasIgnoreCase(any())).thenReturn(Optional.empty());

        List<CandidateSkill> skills = builder.build(ResumeAnalysisResult.stub());

        // stub() WorkExperience has "스텁 컴퍼니" with skills ["Java", "Spring"]
        CandidateSkill java = skills.stream().filter(s -> "Java".equals(s.getSkillName())).findFirst().orElseThrow();
        String excerpt = java.getEvidenceSet().getSources().get(0).getExcerpt();
        assertThat(excerpt).contains("스텁 컴퍼니");
    }

    @Test
    void build_nullResult_returnsEmpty() {
        assertThat(builder.build(null)).isEmpty();
    }
}

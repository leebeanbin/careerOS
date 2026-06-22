package com.careeros.domain.candidate.service;

import com.careeros.domain.candidate.entity.*;
import com.careeros.domain.resume.entity.ResumeAnalysisResult;
import com.careeros.domain.taxonomy.repository.MongoSkillTaxonomyRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class SkillProfileBuilder {

    private final MongoSkillTaxonomyRepository skillTaxonomyRepository;

    public List<CandidateSkill> build(ResumeAnalysisResult analysisResult) {
        if (analysisResult == null || analysisResult.getExtractedSkillNames() == null) {
            return List.of();
        }
        return analysisResult.getExtractedSkillNames().stream()
                .map(name -> {
                    String taxonomyId = skillTaxonomyRepository.findByAliasIgnoreCase(name)
                            .map(t -> t.getSkillId())
                            .orElse(null);
                    String excerpt = extractExcerpt(name, analysisResult);
                    SkillEvidence evidence = SkillEvidence.fromResume(excerpt, EvidenceStrength.MODERATE);
                    EvidenceSet evidenceSet = EvidenceSet.of(List.of(evidence));
                    return CandidateSkill.withTaxonomy(name, taxonomyId, 0.7, EvidenceStrength.MODERATE, evidenceSet);
                })
                .toList();
    }

    private String extractExcerpt(String skillName, ResumeAnalysisResult result) {
        for (ResumeAnalysisResult.WorkExperience exp : result.getWorkExperiences()) {
            if (exp.skills() != null && exp.skills().stream()
                    .anyMatch(s -> s.equalsIgnoreCase(skillName))) {
                return String.format("at %s (%s)", exp.companyName(), exp.startDate());
            }
        }
        for (ResumeAnalysisResult.ProjectSummary proj : result.getProjects()) {
            if (proj.skills() != null && proj.skills().stream()
                    .anyMatch(s -> s.equalsIgnoreCase(skillName))) {
                return String.format("in project: %s", proj.name());
            }
        }
        return skillName;
    }
}

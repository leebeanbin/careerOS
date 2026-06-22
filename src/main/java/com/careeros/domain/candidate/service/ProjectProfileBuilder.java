package com.careeros.domain.candidate.service;

import com.careeros.domain.candidate.entity.CandidateProject;
import com.careeros.domain.candidate.entity.EvidenceSource;
import com.careeros.domain.resume.entity.ResumeAnalysisResult;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class ProjectProfileBuilder {

    public List<CandidateProject> build(ResumeAnalysisResult analysisResult) {
        if (analysisResult == null || analysisResult.getProjects() == null) {
            return List.of();
        }
        return analysisResult.getProjects().stream()
                .map(p -> CandidateProject.of(p.name(), p.description(), p.skills(), EvidenceSource.RESUME))
                .toList();
    }
}

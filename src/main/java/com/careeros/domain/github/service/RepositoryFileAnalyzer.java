package com.careeros.domain.github.service;

import com.careeros.domain.candidate.entity.EvidenceStrength;
import com.careeros.domain.github.client.GithubRepositoryFile;

import java.util.List;

public interface RepositoryFileAnalyzer {

    record SkillFinding(String skillName, EvidenceStrength strength) {}

    List<SkillFinding> analyze(String repositoryFullName, List<GithubRepositoryFile> files);
}

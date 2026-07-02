package com.careeros.domain.candidate.dto;

import com.careeros.domain.candidate.entity.CandidateGraph;
import com.careeros.domain.candidate.entity.CandidatePreference;
import com.careeros.domain.candidate.entity.CandidateSkill;
import com.careeros.domain.candidate.entity.GraphStatus;

import java.time.LocalDateTime;
import java.util.List;

public class CandidateDto {

    public record SkillItem(String skillName, double confidence, String strength, int evidenceScore) {
        public static SkillItem from(CandidateSkill s) {
            return new SkillItem(s.getSkillName(), s.getConfidence(), s.getStrength().name(), s.getEvidenceScore());
        }
    }

    public record GraphResponse(
            String candidateGraphId,
            int version,
            GraphStatus status,
            List<SkillItem> skills,
            String primaryRoleCategory
    ) {
        public static GraphResponse from(CandidateGraph g) {
            List<SkillItem> skills = g.getSkills() == null ? List.of()
                    : g.getSkills().stream().map(SkillItem::from).toList();
            return new GraphResponse(g.getId(), g.getVersion(), g.getStatus(), skills, g.getPrimaryRoleCategory());
        }
    }

    public record PreferenceRequest(
            List<String> countries,
            List<String> employmentTypes,
            List<String> remoteTypes,
            List<String> roleCategories
    ) {}

    public record PreferenceResponse(
            List<String> countries,
            List<String> employmentTypes,
            List<String> remoteTypes,
            List<String> roleCategories,
            LocalDateTime updatedAt
    ) {
        public static PreferenceResponse from(CandidatePreference p) {
            return new PreferenceResponse(p.getCountries(), p.getEmploymentTypes(),
                    p.getRemoteTypes(), p.getRoleCategories(), p.getUpdatedAt());
        }
    }
}

package com.careeros.domain.match.service;

import com.careeros.domain.candidate.entity.CandidateGraph;
import com.careeros.domain.candidate.entity.CandidatePreference;
import com.careeros.domain.candidate.entity.CandidateSkill;
import com.careeros.domain.candidate.entity.EvidenceStrength;
import com.careeros.domain.job.entity.Job;
import com.careeros.domain.job.entity.JobSkill;
import com.careeros.domain.match.entity.ScoreBreakdown;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Component
public class MatchCalculator {

    public ScoreBreakdown calculate(CandidateGraph graph, Job job, CandidatePreference preference) {
        double skillScore = computeSkillScore(graph.getSkills(), job.getRequiredSkills(), job.getPreferredSkills());
        double evidenceScore = computeEvidenceScore(graph.getSkills(), job.getRequiredSkills());
        double roleScore = computeRoleScore(graph, job);
        double preferenceScore = computePreferenceScore(job, preference);
        double freshnessScore = computeFreshnessScore(graph.getUpdatedAt());

        return ScoreBreakdown.of(skillScore, evidenceScore, roleScore, preferenceScore, freshnessScore);
    }

    private double computeSkillScore(List<CandidateSkill> candidateSkills,
                                     List<JobSkill> required, List<JobSkill> preferred) {
        if (required == null || required.isEmpty()) return 50.0;

        Set<String> candidateSkillNames = candidateSkills.stream()
                .map(s -> s.getSkillName().toLowerCase())
                .collect(Collectors.toSet());

        double totalWeight = 0;
        double matchedWeight = 0;

        for (JobSkill req : required) {
            totalWeight += req.getWeight();
            if (candidateSkillNames.contains(req.getSkillName().toLowerCase())) {
                matchedWeight += req.getWeight();
            }
        }
        if (preferred != null) {
            for (JobSkill pref : preferred) {
                totalWeight += pref.getWeight() * 0.5;
                if (candidateSkillNames.contains(pref.getSkillName().toLowerCase())) {
                    matchedWeight += pref.getWeight() * 0.5;
                }
            }
        }

        return totalWeight == 0 ? 50.0 : Math.min(100.0, (matchedWeight / totalWeight) * 100.0);
    }

    private double computeEvidenceScore(List<CandidateSkill> candidateSkills, List<JobSkill> required) {
        if (required == null || required.isEmpty()) return 50.0;

        Map<String, EvidenceStrength> skillStrengthMap = candidateSkills.stream()
                .collect(Collectors.toMap(
                        s -> s.getSkillName().toLowerCase(),
                        CandidateSkill::getStrength,
                        (a, b) -> a.ordinal() <= b.ordinal() ? a : b
                ));

        double total = 0;
        double score = 0;
        for (JobSkill req : required) {
            total += 1.0;
            EvidenceStrength strength = skillStrengthMap.get(req.getSkillName().toLowerCase());
            if (strength == EvidenceStrength.STRONG) score += 1.0;
            else if (strength == EvidenceStrength.MODERATE) score += 0.6;
            else if (strength == EvidenceStrength.WEAK) score += 0.3;
        }

        return total == 0 ? 50.0 : Math.min(100.0, (score / total) * 100.0);
    }

    private double computeRoleScore(CandidateGraph graph, Job job) {
        String jobRole = job.getRoleCategory() != null ? job.getRoleCategory().name() : "UNKNOWN";
        if ("UNKNOWN".equals(jobRole)) return 50.0;

        return graph.getRoleFits().stream()
                .filter(r -> r.getRoleCategory().equalsIgnoreCase(jobRole))
                .mapToDouble(r -> r.getFitScore() * 100.0)
                .findFirst()
                .orElse(0.0);
    }

    private double computePreferenceScore(Job job, CandidatePreference preference) {
        if (preference == null) return 100.0;

        int checks = 0;
        int matches = 0;

        if (!preference.getRemoteTypes().isEmpty()) {
            checks++;
            if (job.getRemoteType() != null &&
                    preference.getRemoteTypes().contains(job.getRemoteType().name())) matches++;
        }
        if (!preference.getEmploymentTypes().isEmpty()) {
            checks++;
            if (job.getEmploymentType() != null &&
                    preference.getEmploymentTypes().contains(job.getEmploymentType().name())) matches++;
        }
        if (!preference.getCountries().isEmpty()) {
            checks++;
            if (job.getCountry() != null &&
                    preference.getCountries().contains(job.getCountry())) matches++;
        }
        if (!preference.getRoleCategories().isEmpty()) {
            checks++;
            if (job.getRoleCategory() != null &&
                    preference.getRoleCategories().contains(job.getRoleCategory().name())) matches++;
        }

        return checks == 0 ? 100.0 : ((double) matches / checks) * 100.0;
    }

    private double computeFreshnessScore(LocalDateTime updatedAt) {
        if (updatedAt == null) return 0.0;
        long daysSinceUpdate = ChronoUnit.DAYS.between(updatedAt, LocalDateTime.now());
        if (daysSinceUpdate <= 7) return 100.0;
        if (daysSinceUpdate <= 30) return 70.0;
        if (daysSinceUpdate <= 90) return 40.0;
        return 10.0;
    }
}

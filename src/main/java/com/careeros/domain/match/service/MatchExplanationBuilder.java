package com.careeros.domain.match.service;

import com.careeros.domain.candidate.entity.CandidateGraph;
import com.careeros.domain.candidate.entity.CandidatePreference;
import com.careeros.domain.candidate.entity.CandidateSkill;
import com.careeros.domain.job.entity.Job;
import com.careeros.domain.job.entity.JobSkill;
import com.careeros.domain.match.entity.MatchExplanation;
import com.careeros.domain.match.entity.ScoreBreakdown;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Component
public class MatchExplanationBuilder {

    public MatchExplanation build(CandidateGraph graph, Job job,
                                   CandidatePreference preference, ScoreBreakdown breakdown) {
        Set<String> candidateSkillNames = graph.getSkills().stream()
                .map(CandidateSkill::getSkillName)
                .map(String::toLowerCase)
                .collect(Collectors.toSet());

        List<String> matchedSkills = new ArrayList<>();
        List<String> missingSkills = new ArrayList<>();

        for (JobSkill req : job.getRequiredSkills()) {
            if (candidateSkillNames.contains(req.getSkillName().toLowerCase())) {
                matchedSkills.add(req.getSkillName());
            } else {
                missingSkills.add(req.getSkillName());
            }
        }

        List<String> preferenceMismatches = buildPreferenceMismatches(job, preference);

        String summary = buildSummary(breakdown.getTotal(), matchedSkills.size(),
                missingSkills.size(), job.getTitle());

        return MatchExplanation.deterministic(summary, matchedSkills, missingSkills, preferenceMismatches);
    }

    private List<String> buildPreferenceMismatches(Job job, CandidatePreference preference) {
        List<String> mismatches = new ArrayList<>();
        if (preference == null) return mismatches;

        if (!preference.getRemoteTypes().isEmpty() && job.getRemoteType() != null
                && !preference.getRemoteTypes().contains(job.getRemoteType().name())) {
            mismatches.add("원격 근무 형태: 선호(" +
                    String.join(", ", preference.getRemoteTypes()) + ") vs 공고(" + job.getRemoteType() + ")");
        }
        if (!preference.getCountries().isEmpty() && job.getCountry() != null
                && !preference.getCountries().contains(job.getCountry())) {
            mismatches.add("국가: 선호(" +
                    String.join(", ", preference.getCountries()) + ") vs 공고(" + job.getCountry() + ")");
        }
        if (!preference.getEmploymentTypes().isEmpty() && job.getEmploymentType() != null
                && !preference.getEmploymentTypes().contains(job.getEmploymentType().name())) {
            mismatches.add("고용 형태: 선호(" +
                    String.join(", ", preference.getEmploymentTypes()) + ") vs 공고(" + job.getEmploymentType() + ")");
        }
        return mismatches;
    }

    private String buildSummary(double score, int matched, int missing, String jobTitle) {
        if (score >= 80) {
            return String.format("'%s' 포지션에 높은 적합도(%.0f점)를 보입니다. 필수 스킬 %d개 매칭.", jobTitle, score, matched);
        } else if (score >= 60) {
            return String.format("'%s' 포지션에 적절한 적합도(%.0f점)를 보입니다. 필수 스킬 %d개 매칭, %d개 부족.", jobTitle, score, matched, missing);
        } else {
            return String.format("'%s' 포지션에 낮은 적합도(%.0f점)입니다. 필수 스킬 %d개가 부족합니다.", jobTitle, score, missing);
        }
    }
}

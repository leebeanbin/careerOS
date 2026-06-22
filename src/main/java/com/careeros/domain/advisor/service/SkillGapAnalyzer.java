package com.careeros.domain.advisor.service;

import com.careeros.domain.advisor.entity.SkillGap;
import com.careeros.domain.candidate.entity.CandidateGraph;
import com.careeros.domain.candidate.entity.CandidateSkill;
import com.careeros.domain.match.entity.Match;
import com.careeros.domain.match.entity.MatchExplanation;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.stream.Collectors;

@Component
public class SkillGapAnalyzer {

    public List<SkillGap> analyze(CandidateGraph graph, List<Match> topMatches) {
        Set<String> candidateSkillNames = graph.getSkills().stream()
                .map(CandidateSkill::getSkillName)
                .map(String::toLowerCase)
                .collect(Collectors.toSet());

        Map<String, Integer> missingSkillFrequency = new LinkedHashMap<>();

        for (Match match : topMatches) {
            MatchExplanation explanation = match.getExplanation();
            if (explanation == null) continue;

            for (String missing : explanation.getMissingSkills()) {
                String key = missing.toLowerCase();
                if (!candidateSkillNames.contains(key)) {
                    missingSkillFrequency.merge(missing, 1, Integer::sum);
                }
            }
        }

        return missingSkillFrequency.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .limit(10)
                .map(e -> SkillGap.of(
                        e.getKey(),
                        e.getValue(),
                        e.getValue() + "개 공고에서 요구하는 스킬입니다."
                ))
                .toList();
    }

    public List<SkillGap> topPriority(List<SkillGap> gaps, int n) {
        return gaps.stream().limit(n).toList();
    }
}

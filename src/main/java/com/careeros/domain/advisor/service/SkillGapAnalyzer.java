package com.careeros.domain.advisor.service;

import com.careeros.domain.advisor.entity.GapType;
import com.careeros.domain.advisor.entity.SkillGap;
import com.careeros.domain.candidate.entity.CandidateGraph;
import com.careeros.domain.candidate.entity.CandidateSkill;
import com.careeros.domain.candidate.entity.EvidenceSource;
import com.careeros.domain.candidate.entity.EvidenceStrength;
import com.careeros.domain.match.entity.Match;
import com.careeros.domain.match.entity.MatchExplanation;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.stream.Collectors;

@Component
public class SkillGapAnalyzer {

    // Skills required by this many or more job postings are classified as MARKET_GAP
    private static final int MARKET_GAP_THRESHOLD = 3;

    public List<SkillGap> analyze(CandidateGraph graph, List<Match> topMatches) {
        List<CandidateSkill> candidateSkills = graph.getSkills() != null ? graph.getSkills() : List.of();

        Set<String> candidateSkillNames = candidateSkills.stream()
                .map(CandidateSkill::getSkillName)
                .map(String::toLowerCase)
                .collect(Collectors.toSet());

        // 1. Missing skills from job postings → SKILL_GAP or MARKET_GAP
        Map<String, Integer> missingSkillFrequency = new LinkedHashMap<>();
        for (Match match : topMatches) {
            MatchExplanation explanation = match.getExplanation();
            if (explanation == null) continue;
            for (String missing : explanation.getMissingSkills()) {
                if (!candidateSkillNames.contains(missing.toLowerCase())) {
                    missingSkillFrequency.merge(missing, 1, Integer::sum);
                }
            }
        }

        List<SkillGap> marketAndSkillGaps = missingSkillFrequency.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .limit(10)
                .map(e -> {
                    int freq = e.getValue();
                    GapType type = freq >= MARKET_GAP_THRESHOLD ? GapType.MARKET_GAP : GapType.SKILL_GAP;
                    String reason = freq >= MARKET_GAP_THRESHOLD
                            ? freq + "개 공고에서 요구하는 핵심 기술입니다."
                            : freq + "개 공고에서 요구하는 스킬입니다.";
                    return SkillGap.of(e.getKey(), freq, reason, type);
                })
                .collect(Collectors.toCollection(ArrayList::new));

        // 2. Skills present but no GitHub evidence → EVIDENCE_GAP
        candidateSkills.stream()
                .filter(skill -> hasResumeOnly(skill))
                .map(skill -> SkillGap.of(
                        skill.getSkillName(), 2,
                        "이력서에 기재됐지만 GitHub에서 실제 사용 증거를 찾을 수 없습니다.",
                        GapType.EVIDENCE_GAP))
                .forEach(marketAndSkillGaps::add);

        // 3. Skills with GitHub evidence but all WEAK → DEPTH_GAP
        candidateSkills.stream()
                .filter(skill -> hasGithubWeakOnly(skill))
                .map(skill -> SkillGap.of(
                        skill.getSkillName(), 1,
                        "GitHub에서 언급은 확인되나 실제 코드 수준의 증거가 부족합니다.",
                        GapType.DEPTH_GAP))
                .forEach(marketAndSkillGaps::add);

        return marketAndSkillGaps;
    }

    public List<SkillGap> topPriority(List<SkillGap> gaps, int n) {
        return gaps.stream().limit(n).toList();
    }

    private boolean hasResumeOnly(CandidateSkill skill) {
        if (skill.getEvidenceSet() == null) return false;
        List<?> sources = skill.getEvidenceSet().getSources();
        if (sources == null || sources.isEmpty()) return false;
        return sources.stream()
                .filter(e -> e instanceof com.careeros.domain.candidate.entity.SkillEvidence)
                .map(e -> (com.careeros.domain.candidate.entity.SkillEvidence) e)
                .allMatch(e -> e.getSource() == EvidenceSource.RESUME);
    }

    private boolean hasGithubWeakOnly(CandidateSkill skill) {
        if (skill.getEvidenceSet() == null) return false;
        List<com.careeros.domain.candidate.entity.SkillEvidence> sources = skill.getEvidenceSet().getSources();
        if (sources == null || sources.isEmpty()) return false;
        boolean hasGithub = sources.stream().anyMatch(e -> e.getSource() == EvidenceSource.GITHUB);
        if (!hasGithub) return false;
        return sources.stream()
                .filter(e -> e.getSource() == EvidenceSource.GITHUB)
                .allMatch(e -> e.getStrength() == EvidenceStrength.WEAK);
    }
}

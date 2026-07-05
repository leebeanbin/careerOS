package com.careeros.domain.advisor.service;

import com.careeros.domain.advisor.entity.GapType;
import com.careeros.domain.advisor.entity.SkillGap;
import com.careeros.domain.candidate.entity.CandidateGraph;
import com.careeros.domain.candidate.entity.CandidateSkill;
import com.careeros.domain.candidate.entity.EvidenceSource;
import com.careeros.domain.candidate.entity.EvidenceStrength;
import com.careeros.domain.candidate.entity.SkillEvidence;
import com.careeros.domain.github.service.analyzer.StructureAnalyzer;
import com.careeros.domain.github.service.analyzer.TestCodeAnalyzer;
import com.careeros.domain.match.entity.Match;
import com.careeros.domain.match.entity.MatchExplanation;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.stream.Collectors;

@Component
public class SkillGapAnalyzer {

    // Skills required by this many or more job postings are classified as MARKET_GAP
    private static final int MARKET_GAP_THRESHOLD = 3;

    /** Bump when this class's classification logic changes meaningfully — mirrors
     *  EmbeddingClient.embedModel() tagging CandidateGraph.embeddingInputHash: a
     *  version change invalidates anything confirmed against the OLD logic (see
     *  AdvisorFewShotBranch — confirmed examples tagged with a stale RULE_VERSION
     *  become replaceable instead of being frozen forever). */
    public static final String RULE_VERSION = "v1";

    public List<SkillGap> analyze(CandidateGraph graph, List<Match> topMatches) {
        List<CandidateSkill> candidateSkills = graph.getSkills() != null ? graph.getSkills() : List.of();

        Set<String> candidateSkillNames = candidateSkills.stream()
                .map(CandidateSkill::getSkillName)
                .map(String::toLowerCase)
                .collect(Collectors.toSet());

        // 1. Missing skills from job postings → SKILL_GAP or MARKET_GAP
        //    frequency keyed lowercase so "React"/"react"/"REACT" count as one skill
        Map<String, Integer> missingSkillFrequency = new LinkedHashMap<>();
        Map<String, String> displayName = new LinkedHashMap<>();
        for (Match match : topMatches) {
            MatchExplanation explanation = match.getExplanation();
            if (explanation == null) continue;
            for (String missing : explanation.getMissingSkills()) {
                String key = missing.toLowerCase();
                if (!candidateSkillNames.contains(key)) {
                    missingSkillFrequency.merge(key, 1, Integer::sum);
                    displayName.putIfAbsent(key, missing);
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
                    return SkillGap.of(displayName.get(e.getKey()), freq, reason, type);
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

        // 4. GitHub connected but structural evidence missing → EXECUTION_GAP / DOCUMENTATION_GAP
        //    "Testing" and "API Documentation" are emitted by TestCodeAnalyzer/StructureAnalyzer,
        //    so their absence on a GitHub-connected profile is a deterministic signal.
        boolean githubConnected = candidateSkills.stream()
                .anyMatch(s -> s.getEvidenceSet() != null && s.getEvidenceSet().getSources() != null
                        && s.getEvidenceSet().getSources().stream()
                                .anyMatch(e -> e.getSource() == EvidenceSource.GITHUB));
        if (githubConnected) {
            if (!candidateSkillNames.contains(TestCodeAnalyzer.TESTING_SKILL.toLowerCase())) {
                marketAndSkillGaps.add(SkillGap.of(TestCodeAnalyzer.TESTING_SKILL, 1,
                        "GitHub 레포지토리에서 테스트 코드가 확인되지 않아 실행 검증 신뢰도가 낮습니다.",
                        GapType.EXECUTION_GAP));
            }
            if (!candidateSkillNames.contains(StructureAnalyzer.API_DOC_SKILL.toLowerCase())) {
                marketAndSkillGaps.add(SkillGap.of(StructureAnalyzer.API_DOC_SKILL, 1,
                        "API 문서(OpenAPI/Swagger) 증거가 없어 설계 설명력이 부족해 보입니다.",
                        GapType.DOCUMENTATION_GAP));
            }
        }

        return marketAndSkillGaps;
    }

    public List<SkillGap> topPriority(List<SkillGap> gaps, int n) {
        return gaps.stream().limit(n).toList();
    }

    private boolean hasResumeOnly(CandidateSkill skill) {
        if (skill.getEvidenceSet() == null) return false;
        List<SkillEvidence> sources = skill.getEvidenceSet().getSources();
        if (sources == null || sources.isEmpty()) return false;
        return sources.stream().allMatch(e -> e.getSource() == EvidenceSource.RESUME);
    }

    private boolean hasGithubWeakOnly(CandidateSkill skill) {
        if (skill.getEvidenceSet() == null) return false;
        List<SkillEvidence> sources = skill.getEvidenceSet().getSources();
        if (sources == null || sources.isEmpty()) return false;
        boolean hasGithub = sources.stream().anyMatch(e -> e.getSource() == EvidenceSource.GITHUB);
        if (!hasGithub) return false;
        return sources.stream()
                .filter(e -> e.getSource() == EvidenceSource.GITHUB)
                .allMatch(e -> e.getStrength() == EvidenceStrength.WEAK);
    }
}

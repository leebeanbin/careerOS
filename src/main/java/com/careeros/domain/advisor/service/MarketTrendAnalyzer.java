package com.careeros.domain.advisor.service;

import com.careeros.domain.advisor.entity.MarketInsight;
import com.careeros.domain.advisor.entity.MarketStats;
import com.careeros.domain.job.entity.Job;
import com.careeros.domain.job.entity.JobSkill;
import com.careeros.domain.job.entity.JobStatus;
import com.careeros.domain.job.repository.JobRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Component
@RequiredArgsConstructor
public class MarketTrendAnalyzer implements MarketStatsService {

    private final JobRepository jobRepository;

    @Override
    public MarketStats computeStats() {
        List<Job> activeJobs = jobRepository.findByStatus(JobStatus.ACTIVE);

        Map<String, Integer> byRole = new TreeMap<>();
        Map<String, Integer> byCountry = new TreeMap<>();
        Map<String, Integer> byRemoteType = new TreeMap<>();
        Map<String, Integer> skillDemands = new HashMap<>();

        for (Job job : activeJobs) {
            if (job.getRoleCategory() != null) {
                byRole.merge(job.getRoleCategory().name(), 1, Integer::sum);
            }
            if (job.getCountry() != null && !job.getCountry().isBlank()) {
                byCountry.merge(job.getCountry(), 1, Integer::sum);
            }
            if (job.getRemoteType() != null) {
                byRemoteType.merge(job.getRemoteType().name(), 1, Integer::sum);
            }
            if (job.getRequiredSkills() != null) {
                for (JobSkill skill : job.getRequiredSkills()) {
                    skillDemands.merge(skill.getSkillName(), 1, Integer::sum);
                }
            }
        }

        Map<String, Integer> topSkills = skillDemands.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .limit(20)
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue,
                        (e1, e2) -> e1, LinkedHashMap::new));

        return MarketStats.of(activeJobs.size(), byRole, byCountry, byRemoteType, topSkills);
    }

    @Override
    public List<MarketInsight> deriveInsights(MarketStats stats) {
        List<MarketInsight> insights = new ArrayList<>();

        if (stats.getTopSkillDemands() != null && !stats.getTopSkillDemands().isEmpty()) {
            Map.Entry<String, Integer> topSkill = stats.getTopSkillDemands().entrySet().iterator().next();
            insights.add(MarketInsight.of(
                    "HOT_SKILL",
                    "가장 수요 높은 스킬: " + topSkill.getKey(),
                    String.format("%s 스킬이 %d개 공고에서 요구되고 있습니다.", topSkill.getKey(), topSkill.getValue()),
                    topSkill.getKey()
            ));
        }

        if (stats.getJobsByRemoteType() != null) {
            int remoteCount = stats.getJobsByRemoteType().getOrDefault("REMOTE", 0)
                    + stats.getJobsByRemoteType().getOrDefault("HYBRID", 0);
            int total = stats.getTotalActiveJobs();
            if (total > 0 && remoteCount * 100 / total > 40) {
                insights.add(MarketInsight.of(
                        "REMOTE_TREND",
                        "원격 근무 공고 증가",
                        String.format("전체 공고의 %d%%가 원격/하이브리드 근무를 지원합니다.", remoteCount * 100 / total),
                        null
                ));
            }
        }

        return insights;
    }
}

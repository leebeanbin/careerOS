package com.careeros.domain.advisor.entity;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.Map;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MarketStats {

    private int totalActiveJobs;
    private Map<String, Integer> jobsByRole;
    private Map<String, Integer> jobsByCountry;
    private Map<String, Integer> jobsByRemoteType;
    private Map<String, Integer> topSkillDemands;

    public static MarketStats of(int totalActiveJobs,
                                  Map<String, Integer> jobsByRole,
                                  Map<String, Integer> jobsByCountry,
                                  Map<String, Integer> jobsByRemoteType,
                                  Map<String, Integer> topSkillDemands) {
        MarketStats stats = new MarketStats();
        stats.totalActiveJobs = totalActiveJobs;
        stats.jobsByRole = jobsByRole != null ? jobsByRole : Map.of();
        stats.jobsByCountry = jobsByCountry != null ? jobsByCountry : Map.of();
        stats.jobsByRemoteType = jobsByRemoteType != null ? jobsByRemoteType : Map.of();
        stats.topSkillDemands = topSkillDemands != null ? topSkillDemands : Map.of();
        return stats;
    }
}

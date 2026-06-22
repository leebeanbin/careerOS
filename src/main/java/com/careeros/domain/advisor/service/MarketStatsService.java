package com.careeros.domain.advisor.service;

import com.careeros.domain.advisor.entity.MarketInsight;
import com.careeros.domain.advisor.entity.MarketStats;

import java.util.List;

public interface MarketStatsService {
    MarketStats computeStats();
    List<MarketInsight> deriveInsights(MarketStats stats);
}

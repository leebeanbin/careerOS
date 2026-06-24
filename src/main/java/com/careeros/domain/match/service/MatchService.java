package com.careeros.domain.match.service;

import com.careeros.domain.match.dto.MatchDto;

import java.util.List;

public interface MatchService {
    List<MatchDto.ListItem> listMatches(Long userId);
    MatchDto.DetailResponse getMatch(String matchId, Long userId);
    void calculateMatch(Long userId, String jobId);
    void hideMatch(String matchId, Long userId);
}

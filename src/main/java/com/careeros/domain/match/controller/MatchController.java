package com.careeros.domain.match.controller;

import com.careeros.domain.match.dto.MatchDto;
import com.careeros.domain.match.service.MatchService;
import com.careeros.global.common.ApiResponse;
import com.careeros.global.security.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/matches")
@RequiredArgsConstructor
public class MatchController {

    private final MatchService matchService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<MatchDto.ListItem>>> listMatches(@CurrentUser Long userId) {
        return ResponseEntity.ok(ApiResponse.success(matchService.listMatches(userId), "매칭 목록 조회 성공"));
    }

    @GetMapping("/{matchId}")
    public ResponseEntity<ApiResponse<MatchDto.DetailResponse>> getMatch(
            @PathVariable String matchId, @CurrentUser Long userId) {
        return ResponseEntity.ok(ApiResponse.success(matchService.getMatch(matchId, userId), "매칭 상세 조회 성공"));
    }

    @PatchMapping("/{matchId}/hide")
    public ResponseEntity<ApiResponse<Void>> hideMatch(
            @PathVariable String matchId, @CurrentUser Long userId) {
        matchService.hideMatch(matchId, userId);
        return ResponseEntity.ok(ApiResponse.success(null, "매칭이 숨김 처리되었습니다."));
    }
}

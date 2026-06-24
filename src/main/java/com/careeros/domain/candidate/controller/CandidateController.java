package com.careeros.domain.candidate.controller;

import com.careeros.domain.candidate.dto.CandidateDto;
import com.careeros.domain.candidate.service.CandidateService;
import com.careeros.global.common.ApiResponse;
import com.careeros.global.security.CurrentUser;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/candidates/me")
@RequiredArgsConstructor
public class CandidateController {

    private final CandidateService candidateService;

    @GetMapping("/graph")
    public ApiResponse<CandidateDto.GraphResponse> getGraph(@CurrentUser Long userId) {
        return ApiResponse.success(candidateService.getGraph(userId), "후보자 그래프를 조회했습니다.");
    }

    @GetMapping("/preferences")
    public ApiResponse<CandidateDto.PreferenceResponse> getPreferences(@CurrentUser Long userId) {
        return ApiResponse.success(candidateService.getPreferences(userId), "선호도를 조회했습니다.");
    }

    @PatchMapping("/preferences")
    public ApiResponse<CandidateDto.PreferenceResponse> updatePreferences(
            @CurrentUser Long userId,
            @Valid @RequestBody CandidateDto.PreferenceRequest request) {
        return ApiResponse.success(candidateService.updatePreferences(userId, request), "선호도가 업데이트되었습니다.");
    }
}

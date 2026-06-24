package com.careeros.domain.github.controller;

import com.careeros.domain.github.dto.GithubDto;
import com.careeros.domain.github.service.GithubService;
import com.careeros.global.common.ApiResponse;
import com.careeros.global.exception.DomainException;
import com.careeros.global.exception.ErrorCode;
import com.careeros.global.security.CurrentUser;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/github")
@RequiredArgsConstructor
public class GithubController {

    private final GithubService githubService;

    @PostMapping("/connect")
    public ResponseEntity<ApiResponse<GithubDto.ConnectResponse>> connect(
            @CurrentUser Long userId,
            @Valid @RequestBody GithubDto.ConnectRequest request) {

        GithubDto.ConnectResponse response = switch (request.mode()) {
            case "oauth" -> {
                if (request.code() == null || request.code().isBlank()) {
                    throw new DomainException(ErrorCode.INVALID_REQUEST, "OAuth code가 필요합니다.");
                }
                yield githubService.connectByOAuth(userId, request.code());
            }
            case "public" -> {
                if (request.username() == null || request.username().isBlank()) {
                    throw new DomainException(ErrorCode.INVALID_REQUEST, "username이 필요합니다.");
                }
                yield githubService.connectByUsername(userId, request.username());
            }
            default -> throw new DomainException(ErrorCode.INVALID_REQUEST, "mode는 oauth 또는 public이어야 합니다.");
        };

        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(response, "GitHub가 연결되었습니다."));
    }

    @GetMapping("/profile")
    public ApiResponse<GithubDto.ProfileResponse> getProfile(@CurrentUser Long userId) {
        return ApiResponse.success(githubService.getProfile(userId), "GitHub 프로필을 조회했습니다.");
    }

    @DeleteMapping("/connect")
    public ResponseEntity<Void> disconnect(@CurrentUser Long userId) {
        githubService.disconnect(userId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/sync")
    public ResponseEntity<ApiResponse<GithubDto.SyncResponse>> startSync(
            @CurrentUser Long userId,
            @RequestBody(required = false) GithubDto.SyncRequest request) {
        boolean force = request != null && request.force();
        return ResponseEntity.accepted().body(ApiResponse.success(githubService.startSync(userId, force), "GitHub 동기화가 시작되었습니다."));
    }

    @GetMapping("/sync/{syncId}")
    public ApiResponse<GithubDto.SyncStatusResponse> getSyncStatus(
            @CurrentUser Long userId,
            @PathVariable String syncId) {
        return ApiResponse.success(githubService.getSyncStatus(userId, syncId), "동기화 상태를 조회했습니다.");
    }

    @GetMapping("/repositories")
    public ApiResponse<GithubDto.RepositoryListResponse> listRepositories(@CurrentUser Long userId) {
        return ApiResponse.success(githubService.listRepositories(userId), "레포지토리 목록을 조회했습니다.");
    }

    @PatchMapping("/repositories/{repositoryId}")
    public ApiResponse<GithubDto.RepositoryUpdateResponse> updateRepository(
            @CurrentUser Long userId,
            @PathVariable String repositoryId,
            @Valid @RequestBody GithubDto.RepositoryUpdateRequest request) {
        return ApiResponse.success(
                githubService.updateRepository(userId, repositoryId, request.included()),
                "레포지토리 설정이 업데이트되었습니다."
        );
    }
}

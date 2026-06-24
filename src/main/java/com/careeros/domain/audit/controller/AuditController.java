package com.careeros.domain.audit.controller;

import com.careeros.domain.audit.dto.AuditDto;
import com.careeros.domain.audit.dto.AuditSearchQuery;
import com.careeros.domain.audit.service.AuditService;
import com.careeros.global.common.ApiResponse;
import com.careeros.global.common.CursorResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import static com.careeros.global.common.ApiResponse.success;

@RestController
@RequestMapping("/api/v1/admin/ai-calls")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AuditController {

    private final AuditService auditService;

    @GetMapping
    public ResponseEntity<ApiResponse<CursorResponse<AuditDto.AiCallHistoryResponse>>> getAiCallHistory(
            @RequestParam(required = false) String useCase,
            @RequestParam(required = false) Boolean success,
            @RequestParam(required = false) String cursor,
            @RequestParam(defaultValue = "20") int size) {
        AuditSearchQuery query = AuditSearchQuery.of(useCase, success, cursor, size);
        return ResponseEntity.ok(success(auditService.getAiCallHistory(query), "AI 호출 이력이 조회되었습니다."));
    }

    @GetMapping("/stats")
    public ResponseEntity<ApiResponse<AuditDto.AiCallStatsResponse>> getAiCallStats() {
        return ResponseEntity.ok(success(auditService.getAiCallStats(), "AI 호출 통계가 조회되었습니다."));
    }
}

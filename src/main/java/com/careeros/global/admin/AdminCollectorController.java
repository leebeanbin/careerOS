package com.careeros.global.admin;

import com.careeros.domain.collector.dto.CollectorDto;
import com.careeros.domain.collector.service.JobCollectionService;
import com.careeros.domain.job.entity.JobSource;
import com.careeros.global.common.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/internal/api/v1/collectors")
@RequiredArgsConstructor
public class AdminCollectorController {

    private final JobCollectionService jobCollectionService;

    @PostMapping("/jobs/run")
    public ResponseEntity<ApiResponse<List<CollectorDto.RunResponse>>> runCollection(
            @RequestBody(required = false) CollectorDto.RunRequest request) {
        List<JobSource> sources = request != null ? request.sources() : null;
        boolean force = request != null && request.force();
        List<CollectorDto.RunResponse> responses = jobCollectionService.runCollection(sources, force);
        return ResponseEntity.ok(ApiResponse.success(responses, "Job collection triggered"));
    }
}

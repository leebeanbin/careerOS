package com.careeros.global.admin;

import com.careeros.domain.collector.dto.CollectorDto;
import com.careeros.domain.collector.entity.CollectionRun;
import com.careeros.domain.collector.repository.CollectionRunRepository;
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
    private final CollectionRunRepository collectionRunRepository;

    @PostMapping("/jobs/run")
    public ResponseEntity<ApiResponse<List<CollectorDto.RunResponse>>> runCollection(
            @RequestBody(required = false) CollectorDto.RunRequest request) {
        List<JobSource> sources = request != null ? request.sources() : null;
        boolean force = request != null && request.force();
        List<CollectorDto.RunResponse> responses = jobCollectionService.runCollection(sources, force);
        return ResponseEntity.ok(ApiResponse.success(responses, "Job collection triggered"));
    }

    @GetMapping("/runs")
    public ResponseEntity<ApiResponse<List<CollectorDto.RunHistoryItem>>> getRunHistory(
            @RequestParam(defaultValue = "20") int limit) {
        int safeLimit = Math.min(limit, 100);
        List<CollectionRun> runs = collectionRunRepository.findRecent(safeLimit);
        List<CollectorDto.RunHistoryItem> items = runs.stream()
                .map(r -> new CollectorDto.RunHistoryItem(
                        r.getId(), r.getSource().name(), r.getStatus().name(),
                        r.getCollectedCount(), r.getUpsertedCount(), r.getFailedCount(),
                        r.getStartedAt(), r.getCompletedAt()))
                .toList();
        return ResponseEntity.ok(ApiResponse.success(items, "Collection run history"));
    }
}

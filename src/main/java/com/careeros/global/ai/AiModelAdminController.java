package com.careeros.global.ai;

import com.careeros.global.common.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Admin endpoints for AI model discovery and live routing.
 *
 * Not authenticated — internal / admin use only. Add IP filter or admin role
 * guard before exposing externally.
 */
@RestController
@RequestMapping("/api/v1/admin/ai")
@RequiredArgsConstructor
public class AiModelAdminController {

    private final BeanllmModelClient modelClient;
    private final LocalModelRecommender recommender;
    private final LocalModelAutoRouter autoRouter;

    /**
     * GET /api/v1/admin/ai/models
     * Returns available models from beanllm and per-use-case recommendations.
     * Does NOT apply anything — read-only.
     */
    @GetMapping("/models")
    public ResponseEntity<ApiResponse<LocalModelRecommender.DiscoveryResult>> getModelRecommendations() {
        var available = modelClient.fetchAvailableModels();
        var result = recommender.recommend(available);
        return ResponseEntity.ok(ApiResponse.success(result, "ok"));
    }

    /**
     * POST /api/v1/admin/ai/models/apply
     * Applies local model recommendations to the live runtime config immediately.
     * Only "local"-sourced recommendations are applied; cloud recommendations are skipped.
     *
     * Returns: { "extraction": "phi3:latest", "advisor": "llama3:70b" } (only changed use cases)
     * Empty map means beanllm is unreachable or no local models are installed.
     */
    @PostMapping("/models/apply")
    public ResponseEntity<ApiResponse<Map<String, String>>> applyLocalModels() {
        var applied = autoRouter.apply();
        return ResponseEntity.ok(ApiResponse.success(applied, "applied " + applied.size() + " use case(s)"));
    }
}

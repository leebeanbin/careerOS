package com.careeros.global.ai;

import com.careeros.global.common.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Admin endpoint to inspect available AI models from beanllm and get
 * per-use-case recommendations for CareerOS's configured model names.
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

    /**
     * GET /api/v1/admin/ai/models
     *
     * Returns:
     * {
     *   "beanllmReachable": true,
     *   "installedLocalModels": ["llama3:8b", "phi3", ...],
     *   "availableCloudProviders": ["openai", "anthropic"],
     *   "recommendations": [
     *     { "useCase": "extraction", "recommendedModel": "phi3", "source": "local", "reason": "...", "alternatives": [...] },
     *     ...
     *   ],
     *   "currentConfig": { "extraction": "gpt-4o-mini", "advisor": "gpt-4o", ... }
     * }
     */
    @GetMapping("/models")
    public ResponseEntity<ApiResponse<LocalModelRecommender.DiscoveryResult>> getModelRecommendations() {
        var available = modelClient.fetchAvailableModels();
        var result = recommender.recommend(available);
        return ResponseEntity.ok(ApiResponse.success(result, "ok"));
    }
}

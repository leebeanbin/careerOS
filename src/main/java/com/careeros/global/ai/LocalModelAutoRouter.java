package com.careeros.global.ai;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * On startup (if app.ai.auto-select-local=true), queries beanllm for installed
 * Ollama models and updates AiProviderProperties.ModelConfig in-place so that
 * subsequent AI calls use local models instead of cloud defaults.
 *
 * Embedding is excluded — BeanllmEmbeddingClient does not pass a model name per request.
 *
 * Can also be triggered at runtime via POST /api/v1/admin/ai/models/apply.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class LocalModelAutoRouter {

    private final BeanllmModelClient modelClient;
    private final LocalModelRecommender recommender;
    private final AiProviderProperties props;

    @EventListener(ApplicationReadyEvent.class)
    public void applyIfEnabled() {
        if (!props.isAutoSelectLocal()) return;
        log.info("auto-select-local=true — querying beanllm for available local models");
        var applied = apply();
        if (applied.isEmpty()) {
            log.info("auto-routing: no local models found, keeping cloud config");
        } else {
            log.info("auto-routing applied: {}", applied);
        }
    }

    /**
     * Queries beanllm, runs the recommender, and applies every "local"-sourced
     * recommendation to AiProviderProperties.ModelConfig.
     *
     * Returns a map of useCase → newModel for the applied changes.
     */
    public Map<String, String> apply() {
        var available = modelClient.fetchAvailableModels();
        var result = recommender.recommend(available);

        Map<String, String> applied = new LinkedHashMap<>();
        for (var rec : result.recommendations()) {
            if (!"local".equals(rec.source())) continue;
            String previous = getCurrentModel(rec.useCase());
            setModel(rec.useCase(), rec.recommendedModel());
            applied.put(rec.useCase(), rec.recommendedModel());
            log.info("auto-routing: {} {} → {}", rec.useCase(), previous, rec.recommendedModel());
        }
        return applied;
    }

    private String getCurrentModel(String useCase) {
        return switch (useCase) {
            case "extraction" -> props.getModel().getExtraction();
            case "advisor"    -> props.getModel().getAdvisor();
            case "vision"     -> props.getModel().getVision();
            default           -> "unknown";
        };
    }

    private void setModel(String useCase, String model) {
        switch (useCase) {
            case "extraction" -> props.getModel().setExtraction(model);
            case "advisor"    -> props.getModel().setAdvisor(model);
            case "vision"     -> props.getModel().setVision(model);
            // embedding: excluded — BeanllmEmbeddingClient does not forward model name
        }
    }
}

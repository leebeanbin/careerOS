package com.careeros.global.ai;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

/**
 * Queries beanllm's model registry to discover available local (Ollama) and cloud models.
 *
 * Endpoint used: GET /api/config/models
 * Response: { "openai": ["gpt-4o", ...], "anthropic": [...], "ollama": ["llama3:8b", ...] }
 *
 * Ollama entries = actually installed local models.
 * Cloud entries = available only if the corresponding API key is set in beanllm's env.
 */
@Component
@Slf4j
public class BeanllmModelClient {

    private final RestClient restClient;
    private final RestClient pullClient;  // ponytail: separate client for model downloads — 1h timeout
    private final ObjectMapper objectMapper;

    public BeanllmModelClient(AiProviderProperties props, ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
        String baseUrl = props.getBeanllmUrl();

        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5_000);
        factory.setReadTimeout(10_000);
        this.restClient = RestClient.builder().baseUrl(baseUrl).requestFactory(factory).build();

        SimpleClientHttpRequestFactory pullFactory = new SimpleClientHttpRequestFactory();
        pullFactory.setConnectTimeout(10_000);
        pullFactory.setReadTimeout(3_600_000);
        this.pullClient = RestClient.builder().baseUrl(baseUrl).requestFactory(pullFactory).build();
    }

    /**
     * Returns available models grouped by provider.
     * Keys: "openai", "anthropic", "google", "ollama", etc.
     * Values: list of model name strings.
     *
     * Returns empty map on any failure — callers should treat absence as "no info available".
     */
    public Map<String, List<String>> fetchAvailableModels() {
        try {
            String body = restClient.get()
                    .uri("/api/config/models")
                    .retrieve()
                    .body(String.class);
            return objectMapper.readValue(body, new TypeReference<>() {});
        } catch (Exception e) {
            log.warn("beanllm model discovery failed: {}", e.getMessage());
            return Map.of();
        }
    }

    /**
     * Downloads an Ollama model via beanllm. Blocks until the download completes.
     * Large models (e.g. qwen3:32b ~20GB) may take several minutes.
     *
     * @throws RuntimeException if beanllm is unreachable or the pull fails
     */
    public void pullModel(String modelName) {
        try {
            String body = objectMapper.writeValueAsString(Map.of("model", modelName));
            pullClient.post()
                    .uri("/ai/models/pull")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .toBodilessEntity();
            log.info("Ollama model pull complete: {}", modelName);
        } catch (Exception e) {
            throw new RuntimeException("Failed to pull model '" + modelName + "': " + e.getMessage(), e);
        }
    }

    /**
     * Deletes a locally installed Ollama model to free storage.
     *
     * @throws RuntimeException if beanllm is unreachable or the delete fails
     */
    public void deleteModel(String modelName) {
        try {
            restClient.delete()
                    .uri("/ai/models/{name}", modelName)
                    .retrieve()
                    .toBodilessEntity();
            log.info("Ollama model deleted: {}", modelName);
        } catch (Exception e) {
            throw new RuntimeException("Failed to delete model '" + modelName + "': " + e.getMessage(), e);
        }
    }
}

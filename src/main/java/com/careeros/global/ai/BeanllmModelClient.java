package com.careeros.global.ai;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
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
    private final ObjectMapper objectMapper;

    public BeanllmModelClient(AiProviderProperties props, ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5_000);
        factory.setReadTimeout(10_000);
        this.restClient = RestClient.builder()
                .baseUrl(props.getBeanllmUrl())
                .requestFactory(factory)
                .build();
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
}

package com.careeros.global.ai;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Maps beanllm's available models to CareerOS use cases and generates recommendations.
 *
 * Use cases: extraction (JSON structured output), advisor (long-context quality), vision, embedding.
 * Local = Ollama installed models. Cloud = openai/anthropic/google with API key.
 *
 * Recommendation priority:
 *   extraction  → small fast models sufficient: phi, mistral, qwen, llama ≤ 8b
 *   advisor     → larger models preferred: llama3:70b, mixtral, or cloud gpt-4o
 *   vision      → qwen2.5vl, llava, or cloud gpt-4o / claude
 *   embedding   → cloud text-embedding-3-small; local nomic-embed-text
 */
@Component
@RequiredArgsConstructor
public class LocalModelRecommender {

    private final AiProviderProperties props;

    public record ModelRecommendation(
            String useCase,
            String recommendedModel,
            String source,       // "local" | "cloud" | "current"
            String reason,
            List<String> alternatives
    ) {}

    public record DiscoveryResult(
            boolean beanllmReachable,
            List<String> installedLocalModels,
            List<String> availableCloudProviders,
            List<ModelRecommendation> recommendations,
            Map<String, String> currentConfig
    ) {}

    public DiscoveryResult recommend(Map<String, List<String>> available) {
        boolean reachable = !available.isEmpty();
        List<String> local = available.getOrDefault("ollama", List.of());
        List<String> cloudProviders = cloudProviders(available);

        List<ModelRecommendation> recs = List.of(
                recommendExtraction(local, cloudProviders),
                recommendAdvisor(local, cloudProviders),
                recommendVision(local, cloudProviders),
                recommendEmbedding(local, cloudProviders)
        );

        Map<String, String> current = Map.of(
                "extraction", props.getModel().getExtraction(),
                "advisor",    props.getModel().getAdvisor(),
                "vision",     props.getModel().getVision(),
                "embedding",  props.getModel().getEmbedding()
        );

        return new DiscoveryResult(reachable, local, cloudProviders, recs, current);
    }

    private ModelRecommendation recommendExtraction(List<String> local, List<String> cloudProviders) {
        // Prefer: phi3 > qwen2.5 > mistral > llama3:8b > cloud gpt-4o-mini
        for (String pattern : List.of("phi3", "phi-3", "qwen2.5", "qwen2", "mistral", "llama3:8b", "llama3.1:8b")) {
            String match = findLocal(local, pattern);
            if (match != null) {
                return new ModelRecommendation("extraction", match, "local",
                        "Small local model, fast structured JSON output", altLocal(local, match));
            }
        }
        if (cloudProviders.contains("openai")) {
            return new ModelRecommendation("extraction", "gpt-4o-mini", "cloud",
                    "No capable local model installed — cloud fallback", List.of());
        }
        return currentRec("extraction", props.getModel().getExtraction());
    }

    private ModelRecommendation recommendAdvisor(List<String> local, List<String> cloudProviders) {
        // Prefer: llama3:70b > mixtral > llama3:8b > cloud gpt-4o
        for (String pattern : List.of("llama3:70b", "llama3.3:70b", "mixtral", "qwen2.5:72b", "llama3:8b")) {
            String match = findLocal(local, pattern);
            if (match != null) {
                return new ModelRecommendation("advisor", match, "local",
                        "Large local model for quality advisor reports", altLocal(local, match));
            }
        }
        if (cloudProviders.contains("openai")) {
            return new ModelRecommendation("advisor", "gpt-4o", "cloud",
                    "Advisor requires high-quality long-context output", List.of());
        }
        if (cloudProviders.contains("anthropic")) {
            return new ModelRecommendation("advisor", "claude-sonnet-4-20250514", "cloud",
                    "Anthropic available, good for advisor reports", List.of());
        }
        return currentRec("advisor", props.getModel().getAdvisor());
    }

    private ModelRecommendation recommendVision(List<String> local, List<String> cloudProviders) {
        // Prefer: qwen2vl > llava > cloud
        for (String pattern : List.of("qwen2vl", "qwen2.5vl", "llava", "bakllava", "moondream")) {
            String match = findLocal(local, pattern);
            if (match != null) {
                return new ModelRecommendation("vision", match, "local",
                        "Vision-capable local model for resume layout review", altLocal(local, match));
            }
        }
        if (cloudProviders.contains("openai")) {
            return new ModelRecommendation("vision", "gpt-4o", "cloud",
                    "No vision-capable local model installed", List.of());
        }
        return currentRec("vision", props.getModel().getVision());
    }

    private ModelRecommendation recommendEmbedding(List<String> local, List<String> cloudProviders) {
        // Prefer: nomic-embed-text (best local) > mxbai-embed > cloud
        for (String pattern : List.of("nomic-embed-text", "mxbai-embed", "all-minilm", "bge-m3")) {
            String match = findLocal(local, pattern);
            if (match != null) {
                return new ModelRecommendation("embedding", match, "local",
                        "Local embedding model — no API cost", altLocal(local, match));
            }
        }
        if (cloudProviders.contains("openai")) {
            return new ModelRecommendation("embedding", "text-embedding-3-small", "cloud",
                    "Fast and cheap cloud embedding, 1536 dims", List.of());
        }
        return currentRec("embedding", props.getModel().getEmbedding());
    }

    private String findLocal(List<String> local, String pattern) {
        return local.stream()
                .filter(m -> m.toLowerCase().contains(pattern.toLowerCase()))
                .findFirst().orElse(null);
    }

    private List<String> altLocal(List<String> local, String exclude) {
        List<String> alts = new ArrayList<>(local);
        alts.remove(exclude);
        return alts.stream().limit(3).toList();
    }

    private List<String> cloudProviders(Map<String, List<String>> available) {
        List<String> providers = new ArrayList<>();
        for (String provider : List.of("openai", "anthropic", "google", "deepseek")) {
            if (available.containsKey(provider) && !available.get(provider).isEmpty()) {
                providers.add(provider);
            }
        }
        return providers;
    }

    private ModelRecommendation currentRec(String useCase, String model) {
        return new ModelRecommendation(useCase, model, "current",
                "beanllm unreachable or no alternatives — keeping current config", List.of());
    }
}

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
                recommendEmbedding(local, cloudProviders),
                recommendOcr(local)
        );

        Map<String, String> current = Map.of(
                "extraction", props.getModel().getExtraction(),
                "advisor",    props.getModel().getAdvisor(),
                "vision",     props.getModel().getVision(),
                "embedding",  props.getModel().getEmbedding()
        );

        return new DiscoveryResult(reachable, local, cloudProviders, recs, current);
    }

    // 2026-06: Qwen3:7b > Qwen3:14b > Gemma3:12b > Phi4 > Qwen2.5 > Mistral > Llama3:8b
    // phi3/mistral:7b deprecated; Qwen3 natively supports JSON schema enforcement
    private ModelRecommendation recommendExtraction(List<String> local, List<String> cloudProviders) {
        for (String pattern : List.of(
                "qwen3:7b", "qwen3:14b", "qwen3:",       // Qwen3 — best Korean + JSON schema
                "gemma3:12b", "gemma3:",                   // Google Gemma3 — 140+ lang
                "phi4:14b", "phi4:",                       // Microsoft Phi4
                "qwen2.5:7b", "qwen2.5:14b", "qwen2.5:",  // Qwen2.5 still solid
                "mistral", "llama3:8b", "llama3.1:8b"      // legacy options
        )) {
            String match = findLocal(local, pattern, "embed");  // exclude embedding models
            if (match != null) {
                return new ModelRecommendation("extraction", match, "local",
                        "2026-06 best local structured JSON extraction (Korean supported)",
                        altLocal(local, match));
            }
        }
        if (cloudProviders.contains("openai")) {
            return new ModelRecommendation("extraction", "gpt-4o-mini", "cloud",
                    "No capable local model installed — cloud fallback", List.of());
        }
        return currentRec("extraction", props.getModel().getExtraction());
    }

    // 2026-06: qwen3:32b surpasses deepseek-r1:32b at same VRAM (20GB Q4); supports thinking mode
    private ModelRecommendation recommendAdvisor(List<String> local, List<String> cloudProviders) {
        for (String pattern : List.of(
                "qwen3:32b",                         // 2026-06 #1: HumanEval 92%, JSON schema, thinking mode
                "deepseek-r1:32b",                   // strong CoT, fallback
                "deepseek-r1:14b",                   // 12GB card
                "deepseek-r1:",                      // any deepseek-r1 variant
                "llama3.3:70b", "llama3:70b",        // still strong, needs 42GB+
                "mixtral:8x7b", "mixtral:",           // MoE option
                "qwen2.5:72b"                         // Qwen large variant
        )) {
            String match = findLocal(local, pattern);
            if (match != null) {
                return new ModelRecommendation("advisor", match, "local",
                        "2026-06 best local reasoning model for advisor reports",
                        altLocal(local, match));
            }
        }
        if (cloudProviders.contains("openai")) {
            return new ModelRecommendation("advisor", "gpt-4o", "cloud",
                    "Advisor requires high-quality long-context reasoning", List.of());
        }
        if (cloudProviders.contains("anthropic")) {
            return new ModelRecommendation("advisor", "claude-sonnet-4-20250514", "cloud",
                    "Anthropic available — strong long-context output", List.of());
        }
        return currentRec("advisor", props.getModel().getAdvisor());
    }

    // 2026-06: qwen3-vl surpasses qwen2.5vl — 32-language OCR, improved document understanding
    private ModelRecommendation recommendVision(List<String> local, List<String> cloudProviders) {
        for (String pattern : List.of(
                "qwen3-vl", "qwen3vl",              // 2026-06 #1: 32-lang OCR, Ollama available
                "qwen2.5vl", "qwen2.5-vl",          // solid fallback
                "gemma3:12b", "gemma3:",             // multimodal, 140+ lang
                "llama3.2-vision", "llama3.2:11b",  // Meta vision model
                "llava", "bakllava", "moondream"     // legacy — last resort
        )) {
            String match = findLocal(local, pattern);
            if (match != null) {
                return new ModelRecommendation("vision", match, "local",
                        "2026-06 best local vision model — 32-language OCR support",
                        altLocal(local, match));
            }
        }
        if (cloudProviders.contains("openai")) {
            return new ModelRecommendation("vision", "gpt-4o", "cloud",
                    "No vision-capable local model installed", List.of());
        }
        return currentRec("vision", props.getModel().getVision());
    }

    // 2026-06: Qwen3-Embedding:8b surpasses text-embedding-3-large on MTEB multilingual
    // bge-m3 remains a solid lightweight alternative
    private ModelRecommendation recommendEmbedding(List<String> local, List<String> cloudProviders) {
        for (String pattern : List.of(
                "qwen3-embedding:8b", "qwen3-embedding:",  // MTEB multilingual #1 (70.58)
                "bge-m3",                                   // 100+ lang, dense+sparse
                "jina-embeddings-v3", "jina-embeddings",    // lightweight alternative
                "mxbai-embed-large", "mxbai-embed",         // 768-dim
                "nomic-embed-text",                         // legacy — still usable
                "all-minilm"
        )) {
            String match = findLocal(local, pattern);
            if (match != null) {
                return new ModelRecommendation("embedding", match, "local",
                        "2026-06 best local embedding — no API cost",
                        altLocal(local, match));
            }
        }
        if (cloudProviders.contains("openai")) {
            return new ModelRecommendation("embedding", "text-embedding-3-small", "cloud",
                    "Fast cloud embedding, 1536 dims", List.of());
        }
        return currentRec("embedding", props.getModel().getEmbedding());
    }

    // 2026-06: glm-ocr (0.9B, OmniDocBench #1 94.62, Korean official) via Ollama
    // unlimited-ocr (3B, Baidu) better for multi-page but no Ollama — beanllm endpoint
    private ModelRecommendation recommendOcr(List<String> local) {
        for (String pattern : List.of("glm-ocr", "deepseek-ocr")) {
            String match = findLocal(local, pattern);
            if (match != null) {
                return new ModelRecommendation("ocr", match, "local",
                        "2026-06 best dedicated OCR — OmniDocBench #1, Korean supported",
                        altLocal(local, match));
            }
        }
        return new ModelRecommendation("ocr", "beanllm-paddleocr", "current",
                "No dedicated OCR model installed — using beanllm PaddleOCR fallback", List.of());
    }

    /** findLocal with optional exclusion keyword (e.g. "embed" to skip embedding models). */
    private String findLocal(List<String> local, String pattern, String... exclude) {
        return local.stream()
                .filter(m -> m.toLowerCase().contains(pattern.toLowerCase()))
                .filter(m -> {
                    for (String ex : exclude) {
                        if (m.toLowerCase().contains(ex.toLowerCase())) return false;
                    }
                    return true;
                })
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

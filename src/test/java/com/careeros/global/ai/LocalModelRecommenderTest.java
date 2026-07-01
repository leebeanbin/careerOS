package com.careeros.global.ai;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class LocalModelRecommenderTest {

    private final AiProviderProperties props = new AiProviderProperties();
    private final LocalModelRecommender recommender = new LocalModelRecommender(props);

    @Test
    void recommend_noBeanllm_returnsCurrentConfig() {
        var result = recommender.recommend(Map.of());

        assertThat(result.beanllmReachable()).isFalse();
        assertThat(result.installedLocalModels()).isEmpty();
        result.recommendations().forEach(rec ->
                assertThat(rec.source()).isEqualTo("current"));
    }

    @Test
    void recommend_qwen3Available_preferredForExtraction() {
        var available = Map.of(
                "ollama", List.of("qwen3:7b", "llama3:8b"),
                "openai", List.of("gpt-4o-mini")
        );
        var result = recommender.recommend(available);

        var extraction = findRec(result, "extraction");
        assertThat(extraction.recommendedModel()).contains("qwen3:7b");
        assertThat(extraction.source()).isEqualTo("local");
    }

    @Test
    void recommend_qwen3EmbeddingNotPickedForExtraction() {
        // qwen3-embedding must NOT be selected as extraction model
        var available = Map.of(
                "ollama", List.of("qwen3-embedding:8b", "llama3:8b"),
                "openai", List.of("gpt-4o-mini")
        );
        var result = recommender.recommend(available);

        var extraction = findRec(result, "extraction");
        assertThat(extraction.recommendedModel()).doesNotContain("embedding");
    }

    @Test
    void recommend_qwen3_32b_preferredOverDeepseekForAdvisor() {
        var available = Map.of(
                "ollama", List.of("qwen3:32b", "deepseek-r1:32b", "qwen3:7b")
        );
        var result = recommender.recommend(available);

        var advisor = findRec(result, "advisor");
        assertThat(advisor.recommendedModel()).isEqualTo("qwen3:32b");
        assertThat(advisor.source()).isEqualTo("local");
    }

    @Test
    void recommend_deepseekR1_usedWhenQwen3_32bAbsent() {
        var available = Map.of(
                "ollama", List.of("deepseek-r1:32b", "qwen3:7b")
        );
        var result = recommender.recommend(available);

        var advisor = findRec(result, "advisor");
        assertThat(advisor.recommendedModel()).contains("deepseek-r1:32b");
        assertThat(advisor.source()).isEqualTo("local");
    }

    @Test
    void recommend_llama3_70bStillWorksForAdvisor() {
        Map<String, List<String>> available = Map.of("ollama", List.of("llama3:70b", "qwen3:7b"));

        var result = recommender.recommend(available);

        var advisor = findRec(result, "advisor");
        assertThat(advisor.recommendedModel()).contains("70b");
        assertThat(advisor.source()).isEqualTo("local");
    }

    @Test
    void recommend_qwen3vl_preferredOverQwen25vlForVision() {
        var available = Map.of(
                "ollama", List.of("qwen3-vl:8b", "qwen2.5vl:7b", "llava:7b")
        );
        var result = recommender.recommend(available);

        var vision = findRec(result, "vision");
        assertThat(vision.recommendedModel()).contains("qwen3-vl");
        assertThat(vision.source()).isEqualTo("local");
    }

    @Test
    void recommend_qwen25vl_usedWhenQwen3vlAbsent() {
        var available = Map.of(
                "ollama", List.of("qwen2.5vl:7b", "llava:7b")
        );
        var result = recommender.recommend(available);

        var vision = findRec(result, "vision");
        assertThat(vision.recommendedModel()).contains("qwen2.5vl");
        assertThat(vision.source()).isEqualTo("local");
    }

    @Test
    void recommend_qwen3Embedding_preferredOverNomicEmbed() {
        var available = Map.of(
                "ollama", List.of("qwen3-embedding:8b", "nomic-embed-text:latest"),
                "openai", List.of("text-embedding-3-small")
        );
        var result = recommender.recommend(available);

        var embedding = findRec(result, "embedding");
        assertThat(embedding.source()).isEqualTo("local");
        assertThat(embedding.recommendedModel()).contains("qwen3-embedding");
    }

    @Test
    void recommend_nomicEmbed_stillWorksAsLocalEmbedding() {
        var available = Map.of(
                "ollama", List.of("nomic-embed-text:latest"),
                "openai", List.of("text-embedding-3-small")
        );
        var result = recommender.recommend(available);

        var embedding = findRec(result, "embedding");
        assertThat(embedding.source()).isEqualTo("local");
    }

    @Test
    void recommend_noLocalModels_cloudOpenaiAvailable_recommendsCloud() {
        Map<String, List<String>> available = Map.of(
                "ollama", List.<String>of(),
                "openai", List.of("gpt-4o-mini")
        );
        var result = recommender.recommend(available);

        var extraction = findRec(result, "extraction");
        assertThat(extraction.source()).isEqualTo("cloud");
        assertThat(extraction.recommendedModel()).isEqualTo("gpt-4o-mini");
    }

    @Test
    void recommend_glmOcr_preferredForOcr() {
        var available = Map.of(
                "ollama", List.of("glm-ocr:latest", "qwen3:7b")
        );
        var result = recommender.recommend(available);

        var ocr = findRec(result, "ocr");
        assertThat(ocr.recommendedModel()).contains("glm-ocr");
        assertThat(ocr.source()).isEqualTo("local");
    }

    @Test
    void recommend_deepseekOcr_usedWhenGlmAbsent() {
        var available = Map.of(
                "ollama", List.of("deepseek-ocr:latest", "qwen3:7b")
        );
        var result = recommender.recommend(available);

        var ocr = findRec(result, "ocr");
        assertThat(ocr.recommendedModel()).contains("deepseek-ocr");
        assertThat(ocr.source()).isEqualTo("local");
    }

    @Test
    void recommend_noOcrModel_fallsBackToCurrent() {
        var available = Map.of(
                "ollama", List.of("qwen3:7b")
        );
        var result = recommender.recommend(available);

        var ocr = findRec(result, "ocr");
        assertThat(ocr.source()).isEqualTo("current");
        assertThat(ocr.recommendedModel()).isEqualTo("beanllm-paddleocr");
    }

    @Test
    void recommend_returnsAllFiveUseCases() {
        var result = recommender.recommend(Map.of());

        assertThat(result.recommendations())
                .extracting(LocalModelRecommender.ModelRecommendation::useCase)
                .containsExactlyInAnyOrder("extraction", "advisor", "vision", "embedding", "ocr");
    }

    @Test
    void recommend_currentConfigPreserved() {
        var result = recommender.recommend(Map.of());

        assertThat(result.currentConfig()).containsEntry("extraction", props.getModel().getExtraction());
        assertThat(result.currentConfig()).containsEntry("advisor", props.getModel().getAdvisor());
    }

    private LocalModelRecommender.ModelRecommendation findRec(
            LocalModelRecommender.DiscoveryResult result, String useCase) {
        return result.recommendations().stream()
                .filter(r -> r.useCase().equals(useCase))
                .findFirst().orElseThrow();
    }
}

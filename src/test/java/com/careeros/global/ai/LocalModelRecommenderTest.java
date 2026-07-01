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
    void recommend_ollamaWithPhi3_recommends_phi3ForExtraction() {
        var available = Map.of(
                "ollama", List.of("phi3:latest", "llama3:8b"),
                "openai", List.of("gpt-4o", "gpt-4o-mini")
        );

        var result = recommender.recommend(available);

        assertThat(result.beanllmReachable()).isTrue();
        var extraction = findRec(result, "extraction");
        assertThat(extraction.recommendedModel()).contains("phi3");
        assertThat(extraction.source()).isEqualTo("local");
    }

    @Test
    void recommend_noLocalModels_cloudOpenaiAvailable_recommendsCloudForExtraction() {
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
    void recommend_largeOllamaModel_recommendsForAdvisor() {
        Map<String, List<String>> available = Map.of("ollama", List.of("llama3:70b", "phi3"));

        var result = recommender.recommend(available);

        var advisor = findRec(result, "advisor");
        assertThat(advisor.recommendedModel()).contains("70b");
        assertThat(advisor.source()).isEqualTo("local");
    }

    @Test
    void recommend_embedModel_preferLocalOverCloud() {
        var available = Map.of(
                "ollama", List.of("nomic-embed-text:latest"),
                "openai", List.of("text-embedding-3-small")
        );

        var result = recommender.recommend(available);

        var embedding = findRec(result, "embedding");
        assertThat(embedding.source()).isEqualTo("local");
        assertThat(embedding.recommendedModel()).contains("nomic-embed-text");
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

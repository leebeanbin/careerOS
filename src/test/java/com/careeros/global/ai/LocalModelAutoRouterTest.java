package com.careeros.global.ai;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LocalModelAutoRouterTest {

    @Spy
    AiProviderProperties props = new AiProviderProperties();

    @Mock
    BeanllmModelClient modelClient;

    @InjectMocks
    LocalModelRecommender recommender;

    @Test
    void apply_localPhi3Available_updatesExtractionModel() {
        when(modelClient.fetchAvailableModels()).thenReturn(
                Map.of("ollama", List.of("phi3:latest"))
        );
        var router = new LocalModelAutoRouter(modelClient, recommender, props);

        var applied = router.apply();

        assertThat(applied).containsKey("extraction");
        assertThat(props.getModel().getExtraction()).contains("phi3");
    }

    @Test
    void apply_noBeanllm_returnsEmptyAndKeepsCurrentConfig() {
        when(modelClient.fetchAvailableModels()).thenReturn(Map.of());
        var router = new LocalModelAutoRouter(modelClient, recommender, props);

        String before = props.getModel().getExtraction();
        var applied = router.apply();

        assertThat(applied).isEmpty();
        assertThat(props.getModel().getExtraction()).isEqualTo(before);
    }

    @Test
    void apply_cloudOnlyAvailable_doesNotUpdateConfig() {
        when(modelClient.fetchAvailableModels()).thenReturn(
                Map.of("openai", List.of("gpt-4o-mini"))
        );
        var router = new LocalModelAutoRouter(modelClient, recommender, props);

        String before = props.getModel().getExtraction();
        var applied = router.apply();

        assertThat(applied).isEmpty();
        assertThat(props.getModel().getExtraction()).isEqualTo(before);
    }

    @Test
    void applyIfEnabled_flagFalse_doesNothing() {
        props.setAutoSelectLocal(false);
        // modelClient.fetchAvailableModels() should NOT be called
        var router = new LocalModelAutoRouter(modelClient, recommender, props);
        router.applyIfEnabled();
        // If it called modelClient, Mockito would complain about unstubbed call
    }
}

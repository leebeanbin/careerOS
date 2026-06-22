package com.careeros.global.ai;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.List;

@Component
@ConditionalOnProperty(name = "app.ai.provider", havingValue = "openai")
@Slf4j
public class OpenAiEmbeddingClient implements EmbeddingClient {

    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final String embeddingModel;

    public OpenAiEmbeddingClient(AiProviderProperties props, ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
        this.embeddingModel = props.getModel().getEmbedding();
        this.restClient = RestClient.builder()
                .baseUrl(props.getBaseUrl())
                .defaultHeader("Authorization", "Bearer " + props.getApiKey())
                .build();
    }

    @Override
    public List<Double> embed(String text) {
        try {
            String body = objectMapper.writeValueAsString(
                    new EmbeddingRequest(embeddingModel, text));

            String responseBody = restClient.post()
                    .uri("/embeddings")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(String.class);

            EmbeddingResponse response = objectMapper.readValue(responseBody, EmbeddingResponse.class);
            return response.data().get(0).embedding();
        } catch (Exception e) {
            throw new AiCallException(AiFailureType.PROVIDER_ERROR, "embedding", "Embedding call failed: " + e.getMessage(), e);
        }
    }

    private record EmbeddingRequest(String model, String input) {}

    private record EmbeddingResponse(List<EmbeddingData> data) {}

    private record EmbeddingData(List<Double> embedding, int index, @JsonProperty("object") String object) {}
}

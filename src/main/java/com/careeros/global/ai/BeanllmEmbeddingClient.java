package com.careeros.global.ai;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.List;

@Component
@ConditionalOnExpression("'${app.ai.provider:openai}' != 'mock'")
@Slf4j
public class BeanllmEmbeddingClient implements EmbeddingClient {

    private final RestClient restClient;
    private final ObjectMapper objectMapper;

    public BeanllmEmbeddingClient(AiProviderProperties props, ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
        this.restClient = RestClient.builder()
                .baseUrl(props.getBeanllmUrl())
                .build();
    }

    @Override
    public List<Double> embed(String text) {
        try {
            String body = objectMapper.writeValueAsString(new EmbedRequest(text));
            String responseBody = restClient.post()
                    .uri("/ai/embed")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(String.class);
            EmbedResponse response = objectMapper.readValue(responseBody, EmbedResponse.class);
            return response.embedding();
        } catch (Exception e) {
            throw new AiCallException(AiFailureType.PROVIDER_ERROR, "embedding",
                    "beanllm embedding failed: " + e.getMessage(), e);
        }
    }

    private record EmbedRequest(String text) {}

    private record EmbedResponse(
            List<Double> embedding,
            @JsonProperty("dimensions") int dimensions
    ) {}
}

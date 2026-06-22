package com.careeros.global.ai;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import java.util.List;

@Component
@ConditionalOnProperty(name = "app.ai.provider", havingValue = "claude")
@Slf4j
public class ClaudeAiClient implements AiClient {

    private static final String ANTHROPIC_VERSION = "2023-06-01";
    private static final int MAX_TOKENS = 4096;

    private final RestClient restClient;
    private final ObjectMapper objectMapper;

    public ClaudeAiClient(AiProviderProperties props, ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        int timeoutMs = props.getTimeoutSeconds() * 1000;
        factory.setConnectTimeout(timeoutMs);
        factory.setReadTimeout(timeoutMs);
        this.restClient = RestClient.builder()
                .baseUrl(props.getBaseUrl())
                .requestFactory(factory)
                .defaultHeader("x-api-key", props.getApiKey())
                .defaultHeader("anthropic-version", ANTHROPIC_VERSION)
                .build();
    }

    @Override
    public AiClientResponse call(String model, String systemPrompt, String userContent, String useCase) {
        ClaudeRequest request = new ClaudeRequest(
                model,
                MAX_TOKENS,
                systemPrompt,
                List.of(new Message("user", userContent))
        );
        try {
            String body = objectMapper.writeValueAsString(request);
            String responseBody = restClient.post()
                    .uri("/v1/messages")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(String.class);

            ClaudeResponse response = objectMapper.readValue(responseBody, ClaudeResponse.class);
            String content = response.content().get(0).text();
            int tokens = response.usage() != null
                    ? response.usage().inputTokens() + response.usage().outputTokens() : 0;
            log.debug("Claude AI call success: useCase={} model={} tokens={}", useCase, model, tokens);
            return new AiClientResponse(content, tokens);

        } catch (HttpClientErrorException e) {
            if (e.getStatusCode() == HttpStatus.TOO_MANY_REQUESTS) {
                throw new AiCallException(AiFailureType.RATE_LIMIT, useCase, "Claude rate limited");
            }
            throw new AiCallException(AiFailureType.PROVIDER_ERROR, useCase,
                    "Claude client error: " + e.getStatusCode());
        } catch (HttpServerErrorException e) {
            throw new AiCallException(AiFailureType.PROVIDER_ERROR, useCase,
                    "Claude server error: " + e.getStatusCode());
        } catch (ResourceAccessException e) {
            throw new AiCallException(AiFailureType.TIMEOUT, useCase, "Claude request timed out", e);
        } catch (AiCallException e) {
            throw e;
        } catch (JsonProcessingException e) {
            throw new AiCallException(AiFailureType.INVALID_JSON, useCase,
                    "Failed to parse Claude response: " + e.getOriginalMessage());
        } catch (Exception e) {
            throw new AiCallException(AiFailureType.PROVIDER_ERROR, useCase,
                    "Unexpected Claude client error: " + e.getMessage(), e);
        }
    }

    private record ClaudeRequest(
            String model,
            @JsonProperty("max_tokens") int maxTokens,
            String system,
            List<Message> messages
    ) {}

    private record Message(String role, String content) {}

    private record ClaudeResponse(List<ContentBlock> content, Usage usage) {}

    private record ContentBlock(String type, String text) {}

    private record Usage(
            @JsonProperty("input_tokens") int inputTokens,
            @JsonProperty("output_tokens") int outputTokens
    ) {}
}

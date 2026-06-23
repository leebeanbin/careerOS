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
@ConditionalOnProperty(name = "app.ai.provider", havingValue = "openai")
@Slf4j
public class OpenAiCompatibleAiClient implements AiClient {

    private final RestClient restClient;
    private final ObjectMapper objectMapper;

    public OpenAiCompatibleAiClient(AiProviderProperties props, ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        int timeoutMs = props.getTimeoutSeconds() * 1000;
        factory.setConnectTimeout(timeoutMs);
        factory.setReadTimeout(timeoutMs);
        this.restClient = RestClient.builder()
                .baseUrl(props.getBaseUrl())
                .requestFactory(factory)
                .defaultHeader("Authorization", "Bearer " + props.getApiKey())
                .build();
    }

    @Override
    public AiClientResponse call(String model, String systemPrompt, String userContent, String useCase) {
        ChatRequest request = new ChatRequest(
                model,
                List.of(new Message("system", systemPrompt), new Message("user", userContent)),
                new ResponseFormat("json_object"),
                0
        );
        try {
            String body = objectMapper.writeValueAsString(request);
            String responseBody = restClient.post()
                    .uri("/chat/completions")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(String.class);

            ChatResponse response = objectMapper.readValue(responseBody, ChatResponse.class);
            String content = response.choices().get(0).message().content();
            int tokens = response.usage() != null ? response.usage().totalTokens() : 0;
            log.debug("AI call success: useCase={} model={} tokens={}", useCase, model, tokens);
            return new AiClientResponse(content, tokens);

        } catch (HttpClientErrorException e) {
            if (e.getStatusCode() == HttpStatus.TOO_MANY_REQUESTS) {
                throw new AiCallException(AiFailureType.RATE_LIMIT, useCase, "AI provider rate limited");
            }
            throw new AiCallException(AiFailureType.PROVIDER_ERROR, useCase,
                    "AI provider client error: " + e.getStatusCode());
        } catch (HttpServerErrorException e) {
            throw new AiCallException(AiFailureType.PROVIDER_ERROR, useCase,
                    "AI provider server error: " + e.getStatusCode());
        } catch (ResourceAccessException e) {
            throw new AiCallException(AiFailureType.TIMEOUT, useCase, "AI request timed out", e);
        } catch (AiCallException e) {
            throw e;
        } catch (JsonProcessingException e) {
            throw new AiCallException(AiFailureType.INVALID_JSON, useCase, "Failed to parse AI response: " + e.getOriginalMessage());
        } catch (Exception e) {
            throw new AiCallException(AiFailureType.PROVIDER_ERROR, useCase, "Unexpected AI client error: " + e.getMessage(), e);
        }
    }

    @Override
    public AiClientResponse callWithImage(String model, String systemPrompt, String base64Image, String useCase) {
        VisionRequest request = new VisionRequest(
                model,
                List.of(
                        new VisionMessage("system", List.of(new TextPart("text", systemPrompt))),
                        new VisionMessage("user", List.of(
                                new ImagePart("image_url", new ImageUrl("data:image/png;base64," + base64Image))
                        ))
                ),
                0
        );
        try {
            String body = objectMapper.writeValueAsString(request);
            String responseBody = restClient.post()
                    .uri("/chat/completions")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(String.class);
            ChatResponse response = objectMapper.readValue(responseBody, ChatResponse.class);
            String content = response.choices().get(0).message().content();
            int tokens = response.usage() != null ? response.usage().totalTokens() : 0;
            log.debug("Vision AI call success: useCase={} model={} tokens={}", useCase, model, tokens);
            return new AiClientResponse(content, tokens);
        } catch (HttpClientErrorException e) {
            if (e.getStatusCode() == HttpStatus.TOO_MANY_REQUESTS) {
                throw new AiCallException(AiFailureType.RATE_LIMIT, useCase, "AI provider rate limited");
            }
            throw new AiCallException(AiFailureType.PROVIDER_ERROR, useCase,
                    "AI provider client error: " + e.getStatusCode());
        } catch (HttpServerErrorException e) {
            throw new AiCallException(AiFailureType.PROVIDER_ERROR, useCase,
                    "AI provider server error: " + e.getStatusCode());
        } catch (ResourceAccessException e) {
            throw new AiCallException(AiFailureType.TIMEOUT, useCase, "AI request timed out", e);
        } catch (AiCallException e) {
            throw e;
        } catch (Exception e) {
            throw new AiCallException(AiFailureType.PROVIDER_ERROR, useCase,
                    "Unexpected AI client error: " + e.getMessage(), e);
        }
    }

    private record ChatRequest(
            String model,
            List<Message> messages,
            @JsonProperty("response_format") ResponseFormat responseFormat,
            int temperature
    ) {}

    private record Message(String role, String content) {}

    private record ResponseFormat(String type) {}

    private record VisionRequest(String model, List<VisionMessage> messages, int temperature) {}

    private record VisionMessage(String role, List<Object> content) {}

    private record TextPart(String type, String text) {}

    private record ImagePart(String type, @JsonProperty("image_url") ImageUrl imageUrl) {}

    private record ImageUrl(String url) {}

    private record ChatResponse(List<Choice> choices, Usage usage) {}

    private record Choice(Message message) {}

    private record Usage(@JsonProperty("total_tokens") int totalTokens) {}
}

package com.careeros.global.ai;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
@ConditionalOnExpression("'${app.ai.provider:openai}' != 'mock'")
@Slf4j
public class BeanllmAiClient implements AiClient {

    private final RestClient restClient;
    private final RestClient localRestClient;  // ponytail: separate client for airllm/ models — higher timeout, no retry overhead
    private final ObjectMapper objectMapper;

    public BeanllmAiClient(AiProviderProperties props, ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
        String baseUrl = props.getBeanllmUrl();

        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        int timeoutMs = props.getTimeoutSeconds() * 1000;
        factory.setConnectTimeout(timeoutMs);
        factory.setReadTimeout(timeoutMs);
        this.restClient = RestClient.builder().baseUrl(baseUrl).requestFactory(factory).build();

        SimpleClientHttpRequestFactory localFactory = new SimpleClientHttpRequestFactory();
        int localTimeoutMs = props.getLocalTimeoutSeconds() * 1000;
        localFactory.setConnectTimeout(localTimeoutMs);
        localFactory.setReadTimeout(localTimeoutMs);
        this.localRestClient = RestClient.builder().baseUrl(baseUrl).requestFactory(localFactory).build();
    }

    private RestClient clientFor(String model) {
        return isCloudModel(model) ? restClient : localRestClient;
    }

    /** Local inference (Ollama on this machine) routinely takes 30-60s per call —
     *  the short cloud timeout aborted valid responses mid-stream. Anything that
     *  isn't a known cloud model family gets the long-timeout client. */
    private static boolean isCloudModel(String model) {
        if (model == null) return true;
        return model.startsWith("gpt-") || model.startsWith("o1") || model.startsWith("o3")
                || model.startsWith("claude-") || model.startsWith("text-embedding");
    }

    /** Structured-output use cases run at temperature 0 — provider defaults (Ollama 0.8)
     *  make JSON extraction nondeterministic, causing schema failures and retry churn.
     *  Generative use cases (advisor narrative, layout review) keep the provider default. */
    private static final java.util.Set<String> DETERMINISTIC_USE_CASES = java.util.Set.of(
            "RESUME_ANALYSIS", "JOB_NORMALIZATION", "GITHUB_REPO_ANALYSIS");

    private static Double temperatureFor(String useCase) {
        return DETERMINISTIC_USE_CASES.contains(useCase) ? 0.0 : null;
    }

    @Override
    public AiClientResponse call(String model, String systemPrompt, String userContent, String useCase) {
        BeanllmRequest request = new BeanllmRequest(model, systemPrompt, userContent, null, temperatureFor(useCase));
        return doCall(request, useCase);
    }

    @Override
    public AiClientResponse callWithImage(String model, String systemPrompt, String base64Image, String useCase) {
        BeanllmRequest request = new BeanllmRequest(model, systemPrompt, null, base64Image, temperatureFor(useCase));
        return doCall(request, useCase);
    }

    private AiClientResponse doCall(BeanllmRequest request, String useCase) {
        try {
            String body = objectMapper.writeValueAsString(request);
            String responseBody = clientFor(request.model()).post()
                    .uri("/ai/complete")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(String.class);

            BeanllmResponse response = objectMapper.readValue(responseBody, BeanllmResponse.class);
            log.debug("beanllm call success: useCase={} model={} tokens={}", useCase, request.model(), response.tokensUsed());
            return new AiClientResponse(response.content(), response.tokensUsed());

        } catch (HttpClientErrorException e) {
            if (e.getStatusCode() == HttpStatus.TOO_MANY_REQUESTS) {
                throw new AiCallException(AiFailureType.RATE_LIMIT, useCase, "beanllm rate limited");
            }
            throw new AiCallException(AiFailureType.PROVIDER_ERROR, useCase,
                    "beanllm client error: " + e.getStatusCode());
        } catch (HttpServerErrorException e) {
            throw new AiCallException(AiFailureType.PROVIDER_ERROR, useCase,
                    "beanllm server error: " + e.getStatusCode());
        } catch (ResourceAccessException e) {
            throw new AiCallException(AiFailureType.TIMEOUT, useCase, "beanllm request timed out", e);
        } catch (AiCallException e) {
            throw e;
        } catch (JsonProcessingException e) {
            throw new AiCallException(AiFailureType.INVALID_JSON, useCase,
                    "Failed to parse beanllm response: " + e.getOriginalMessage());
        } catch (RestClientException e) {
            // A read-timeout mid-stream throws IOException, but HttpMessageConverterExtractor
            // wraps it as RestClientException (not ResourceAccessException) — misclassified
            // as PROVIDER_ERROR here would corrupt the failuresByType observability signal
            if (isTimeoutCause(e)) {
                throw new AiCallException(AiFailureType.TIMEOUT, useCase,
                        "beanllm request timed out mid-response: " + e.getMessage(), e);
            }
            throw new AiCallException(AiFailureType.PROVIDER_ERROR, useCase,
                    "beanllm request error: " + e.getMessage(), e);
        } catch (Exception e) {
            throw new AiCallException(AiFailureType.PROVIDER_ERROR, useCase,
                    "Unexpected beanllm error: " + e.getMessage(), e);
        }
    }

    private static boolean isTimeoutCause(Throwable e) {
        for (Throwable cause = e; cause != null; cause = cause.getCause()) {
            if (cause instanceof java.net.SocketTimeoutException) return true;
        }
        return false;
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private record BeanllmRequest(
            String model,
            String system,
            String content,
            @JsonProperty("image_base64") String imageBase64,
            Double temperature
    ) {}

    private record BeanllmResponse(
            String content,
            @JsonProperty("tokens_used") int tokensUsed
    ) {}
}

package com.careeros.global.ai;

public interface AiClient {

    AiClientResponse call(String model, String systemPrompt, String userContent, String useCase);

    default AiClientResponse callWithImage(String model, String systemPrompt, String base64Image, String useCase) {
        throw new UnsupportedOperationException("Vision not supported by this AI provider");
    }

    record AiClientResponse(String content, int tokensUsed) {}
}

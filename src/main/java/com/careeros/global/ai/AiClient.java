package com.careeros.global.ai;

public interface AiClient {

    AiClientResponse call(String model, String systemPrompt, String userContent, String useCase);

    record AiClientResponse(String content, int tokensUsed) {}
}

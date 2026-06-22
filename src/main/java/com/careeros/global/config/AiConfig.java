package com.careeros.global.config;

import com.careeros.global.ai.EmbeddingClient;
import com.careeros.global.ai.StubEmbeddingClient;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AiConfig {

    @Bean
    @ConditionalOnMissingBean(EmbeddingClient.class)
    public EmbeddingClient stubEmbeddingClient() {
        return new StubEmbeddingClient();
    }
}

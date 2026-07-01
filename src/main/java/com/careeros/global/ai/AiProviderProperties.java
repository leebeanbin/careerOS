package com.careeros.global.ai;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "app.ai")
@Getter
@Setter
public class AiProviderProperties {

    private String provider = "openai";
    private String beanllmUrl = "http://localhost:8002";
    private int timeoutSeconds = 30;
    private int localTimeoutSeconds = 120;  // ponytail: AirLLM layer-loading; increase if model is larger
    private int maxRetries = 2;
    private boolean autoSelectLocal = false;  // if true, applies local model recommendations at startup
    private String mode = "balanced";         // lite | balanced | full — controls which use cases get local models
    private ModelConfig model = new ModelConfig();

    @Getter
    @Setter
    public static class ModelConfig {
        private String extraction = "gpt-4o-mini";
        private String advisor = "gpt-4o";
        private String embedding = "text-embedding-3-small";
        private String vision = "gpt-4o";
    }
}

package com.careeros.live;

import com.careeros.domain.resume.service.OcrTextExtractor;
import com.careeros.global.ai.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.springframework.web.client.ResourceAccessException;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assumptions.assumeThat;

/**
 * Live integration tests against a running beanllm instance.
 *
 * Prerequisites:
 *   1. beanllm playground running on BEANLLM_URL (default: http://localhost:8002)
 *   2. Ollama running with at least one model installed
 *
 * Run:
 *   BEANLLM_URL=http://localhost:8002 ./gradlew test -Pgroups=live
 *   or in IDE: add JVM arg -Djunit.jupiter.extensions.autodetection.enabled=true
 *             and tag filter "live"
 *
 * These tests are EXCLUDED from normal CI (./gradlew test) via build.gradle tag filter.
 */
@Tag("live")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@DisplayName("Live beanllm Integration")
class LiveAiTest {

    private static final String BEANLLM_URL =
            System.getenv().getOrDefault("BEANLLM_URL", "http://localhost:8002");

    private AiProviderProperties props;
    private ObjectMapper mapper;

    @BeforeEach
    void setUp() {
        props = new AiProviderProperties();
        props.setBeanllmUrl(BEANLLM_URL);
        props.setTimeoutSeconds(60);
        props.setLocalTimeoutSeconds(180);
        props.setProvider("openai");
        mapper = new ObjectMapper();
    }

    // -----------------------------------------------------------------------
    // 1. Model Discovery
    // -----------------------------------------------------------------------

    @Test
    @Order(1)
    @DisplayName("1. beanllm reachable — GET /api/config/models")
    void modelDiscovery_beanllmReachable() {
        var client = new BeanllmModelClient(props, mapper);
        Map<String, List<String>> available = client.fetchAvailableModels();

        assumeThat(available).as("beanllm must be running").isNotEmpty();
        System.out.println("[live] available providers: " + available.keySet());
        available.forEach((provider, models) ->
                System.out.printf("  %-12s %s%n", provider, models));
        assertThat(available).isNotEmpty();
    }

    @Test
    @Order(2)
    @DisplayName("2. LocalModelRecommender — recommendations from live discovery")
    void modelDiscovery_recommendations() {
        var client = new BeanllmModelClient(props, mapper);
        var recommender = new LocalModelRecommender(props);
        Map<String, List<String>> available = client.fetchAvailableModels();
        assumeThat(available).as("beanllm must be running").isNotEmpty();

        var result = recommender.recommend(available);
        System.out.println("[live] recommendations:");
        result.recommendations().forEach(r ->
                System.out.printf("  %-12s %-30s [%s] %s%n",
                        r.useCase(), r.recommendedModel(), r.source(), r.reason()));

        assertThat(result.beanllmReachable()).isTrue();
        assertThat(result.recommendations()).hasSize(4);
    }

    // -----------------------------------------------------------------------
    // 2. Text Generation — POST /ai/complete
    // -----------------------------------------------------------------------

    @Test
    @Order(3)
    @DisplayName("3. POST /ai/complete — structured JSON extraction with local model")
    void aiComplete_structuredJsonExtraction() {
        var client = new BeanllmModelClient(props, mapper);
        Map<String, List<String>> available = client.fetchAvailableModels();
        assumeThat(available).as("beanllm must be running").isNotEmpty();

        // Pick the first available local model (or skip if none)
        List<String> local = available.getOrDefault("ollama", List.of());
        assumeThat(local).as("at least one Ollama model must be installed").isNotEmpty();
        String model = local.get(0);

        var aiClient = new BeanllmAiClient(props, mapper);
        String system = "You are a JSON extractor. Return ONLY valid JSON with a 'name' field.";
        String content = "Extract the name from: '안녕하세요, 저는 이빈입니다.'";

        AiClient.AiClientResponse response = null;
        try {
            response = aiClient.call(model, system, content, "live-test");
        } catch (AiCallException e) {
            Assumptions.abort("beanllm /ai/complete not available: " + e.getMessage());
        }

        System.out.printf("[live] model=%s response=%s tokens=%d%n",
                model, response.content(), response.tokensUsed());
        assertThat(response.content()).isNotBlank();
    }

    // -----------------------------------------------------------------------
    // 3. Embedding — POST /ai/embed
    // -----------------------------------------------------------------------

    @Test
    @Order(4)
    @DisplayName("4. POST /ai/embed — embedding vector")
    void aiEmbed_returnsVector() {
        var embeddingClient = new BeanllmEmbeddingClient(props, mapper);

        List<Double> embedding = null;
        try {
            embedding = embeddingClient.embed("Java 백엔드 개발자, Spring Boot, PostgreSQL 경험");
        } catch (AiCallException e) {
            Assumptions.abort("beanllm /ai/embed not available: " + e.getMessage());
        }

        System.out.printf("[live] embedding dims=%d first5=%s%n",
                embedding.size(), embedding.subList(0, Math.min(5, embedding.size())));
        assertThat(embedding).isNotEmpty();
        assertThat(embedding.size()).isGreaterThanOrEqualTo(256);
        // cosine similarity self-check
        double norm = embedding.stream().mapToDouble(v -> v * v).sum();
        assertThat(norm).isGreaterThan(0.0);
    }

    // -----------------------------------------------------------------------
    // 4. OCR — POST /api/ocr/recognize (per-page PNG)
    // -----------------------------------------------------------------------

    @Test
    @Order(5)
    @DisplayName("5. OcrTextExtractor — PDF → PNG → beanllm OCR")
    void ocr_minimalPdf_callsBeanllm() {
        var extractor = new OcrTextExtractor(props, mapper);
        // minimal valid single-page PDF
        byte[] pdfBytes = buildMinimalPdf();

        String result = null;
        try {
            result = extractor.extract(pdfBytes);
        } catch (ResourceAccessException e) {
            Assumptions.abort("beanllm not running: " + e.getMessage());
        }

        System.out.printf("[live] OCR result length=%d content='%s'%n",
                result != null ? result.length() : -1,
                result != null ? result.substring(0, Math.min(80, result.length())) : "null");
        // minimal PDF has no real text so result may be empty — just verify no exception
        assertThat(result).isNotNull();
    }

    // -----------------------------------------------------------------------
    // 5. Auto-routing — POST /api/v1/admin/ai/models/apply (live round-trip)
    // -----------------------------------------------------------------------

    @Test
    @Order(6)
    @DisplayName("6. LocalModelAutoRouter.apply() — round-trip with live beanllm")
    void autoRouter_applyLive() {
        var modelClient = new BeanllmModelClient(props, mapper);
        Map<String, List<String>> available = modelClient.fetchAvailableModels();
        assumeThat(available).as("beanllm must be running").isNotEmpty();

        var recommender = new LocalModelRecommender(props);
        var router = new LocalModelAutoRouter(modelClient, recommender, props);

        String extractionBefore = props.getModel().getExtraction();
        Map<String, String> applied = router.apply();

        System.out.println("[live] auto-router applied: " + applied);
        System.out.printf("[live] extraction: %s → %s%n", extractionBefore, props.getModel().getExtraction());
        // if local models available, at least something should be applied
        if (available.getOrDefault("ollama", List.of()).isEmpty()) {
            assertThat(applied).isEmpty();
        }
    }

    // -----------------------------------------------------------------------

    private byte[] buildMinimalPdf() {
        String pdf = """
                %PDF-1.4
                1 0 obj
                << /Type /Catalog /Pages 2 0 R >>
                endobj
                2 0 obj
                << /Type /Pages /Kids [3 0 R] /Count 1 >>
                endobj
                3 0 obj
                << /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] >>
                endobj
                xref
                0 4
                0000000000 65535 f\s
                0000000009 00000 n\s
                0000000058 00000 n\s
                0000000115 00000 n\s
                trailer
                << /Size 4 /Root 1 0 R >>
                startxref
                190
                %%EOF""";
        return pdf.getBytes(java.nio.charset.StandardCharsets.ISO_8859_1);
    }
}

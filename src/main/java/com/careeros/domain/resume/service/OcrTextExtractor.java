package com.careeros.domain.resume.service;

import com.careeros.global.ai.AiProviderProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import net.sourceforge.tess4j.Tesseract;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import software.amazon.awssdk.core.SdkBytes;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.textract.TextractClient;
import software.amazon.awssdk.services.textract.model.*;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.Base64;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * OCR fallback for scanned/image-based PDFs where PDFBox yields no text.
 *
 * Providers:
 *   glm-ocr       — per-page PNG → Ollama glm-ocr via beanllm (OmniDocBench #1, Korean)
 *   unlimited-ocr — PDF base64 → beanllm unlimited-ocr (Baidu, best for multi-page docs)
 *   beanllm       (default) — per-page PNG → beanllm PaddleOCR /api/ocr/recognize
 *   tesseract     — uses local Tesseract binary (tess4j)
 *   textract      — delegates to AWS Textract
 *
 * Config:
 *   app.resume.ocr.provider   = glm-ocr | unlimited-ocr | beanllm | tesseract | textract
 *   app.resume.ocr.language   = kor+eng  (default: kor+eng)
 */
@Component
@Slf4j
public class OcrTextExtractor {

    @Value("${app.resume.ocr.provider:beanllm}")
    private String provider;

    @Value("${app.resume.ocr.language:kor+eng}")
    private String language;

    @Value("${app.resume.ocr.tesseract.data-path:}")
    private String tessDataPath;

    @Value("${app.resume.ocr.textract.region:us-east-1}")
    private String textractRegion;

    private final RestClient beanllmClient;
    private final ObjectMapper objectMapper;

    public OcrTextExtractor(AiProviderProperties props, ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        int timeoutMs = props.getLocalTimeoutSeconds() * 1000;
        factory.setConnectTimeout(timeoutMs);
        factory.setReadTimeout(timeoutMs);
        this.beanllmClient = RestClient.builder()
                .baseUrl(props.getBeanllmUrl())
                .requestFactory(factory)
                .build();
    }

    public String extract(byte[] pdfBytes) {
        if (pdfBytes == null || pdfBytes.length == 0) return "";
        return switch (provider) {
            case "glm-ocr"       -> extractWithGlmOcr(pdfBytes);
            case "unlimited-ocr" -> extractWithUnlimitedOcr(pdfBytes);
            case "textract"      -> extractWithTextract(pdfBytes);
            case "tesseract"     -> extractWithTesseract(pdfBytes);
            default              -> extractWithBeanllm(pdfBytes);
        };
    }

    /** Per-page PNG → beanllm POST /ai/ocr/glm → Ollama glm-ocr (OmniDocBench #1). */
    private String extractWithGlmOcr(byte[] pdfBytes) {
        try (PDDocument doc = Loader.loadPDF(pdfBytes)) {
            PDFRenderer renderer = new PDFRenderer(doc);
            StringBuilder sb = new StringBuilder();
            for (int page = 0; page < doc.getNumberOfPages(); page++) {
                BufferedImage img = renderer.renderImageWithDPI(page, 200);
                ByteArrayOutputStream imgOut = new ByteArrayOutputStream();
                ImageIO.write(img, "png", imgOut);

                HttpHeaders fileHeaders = new HttpHeaders();
                fileHeaders.setContentType(MediaType.IMAGE_PNG);
                MultiValueMap<String, Object> form = new LinkedMultiValueMap<>();
                form.add("file", new HttpEntity<>(imgOut.toByteArray(), fileHeaders));

                String responseBody = beanllmClient.post()
                        .uri("/ai/ocr/glm")
                        .contentType(MediaType.MULTIPART_FORM_DATA)
                        .body(form)
                        .retrieve()
                        .body(String.class);

                BeanllmOcrResponse resp = objectMapper.readValue(responseBody, BeanllmOcrResponse.class);
                if (resp.text() != null && !resp.text().isBlank()) sb.append(resp.text()).append("\n");
            }
            String result = sb.toString().strip();
            log.debug("glm-ocr extracted {} chars from {} pages", result.length(), doc.getNumberOfPages());
            return result;
        } catch (Exception e) {
            log.warn("glm-ocr failed, returning empty: {}", e.getMessage());
            return "";
        }
    }

    /** PDF base64 → beanllm POST /ai/ocr/unlimited → Baidu unlimited-ocr (multi-page). */
    private String extractWithUnlimitedOcr(byte[] pdfBytes) {
        try {
            String base64 = Base64.getEncoder().encodeToString(pdfBytes);
            String body = objectMapper.writeValueAsString(Map.of("pdf_base64", base64, "language", language));
            String responseBody = beanllmClient.post()
                    .uri("/ai/ocr/unlimited")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(String.class);
            UnlimitedOcrResponse resp = objectMapper.readValue(responseBody, UnlimitedOcrResponse.class);
            String result = resp.text() != null ? resp.text() : "";
            log.debug("unlimited-ocr extracted {} chars, pages={}", result.length(), resp.pageCount());
            return result;
        } catch (Exception e) {
            log.warn("unlimited-ocr failed, returning empty: {}", e.getMessage());
            return "";
        }
    }

    /**
     * Renders each PDF page to a PNG at 200 DPI and sends it to beanllm's
     * POST /api/ocr/recognize (multipart image upload). Pages are concatenated.
     */
    private String extractWithBeanllm(byte[] pdfBytes) {
        try (PDDocument doc = Loader.loadPDF(pdfBytes)) {
            PDFRenderer renderer = new PDFRenderer(doc);
            StringBuilder sb = new StringBuilder();

            for (int page = 0; page < doc.getNumberOfPages(); page++) {
                BufferedImage img = renderer.renderImageWithDPI(page, 200);
                ByteArrayOutputStream imgOut = new ByteArrayOutputStream();
                ImageIO.write(img, "png", imgOut);

                String pageText = ocrPage(imgOut.toByteArray(), page);
                if (!pageText.isBlank()) sb.append(pageText).append("\n");
            }

            String result = sb.toString().strip();
            log.debug("beanllm OCR {} chars from {} pages", result.length(), doc.getNumberOfPages());
            return result;
        } catch (Exception e) {
            log.warn("beanllm OCR failed, returning empty: {}", e.getMessage());
            return "";
        }
    }

    private String ocrPage(byte[] pngBytes, int pageIndex) {
        try {
            HttpHeaders fileHeaders = new HttpHeaders();
            fileHeaders.setContentType(MediaType.IMAGE_PNG);

            MultiValueMap<String, Object> form = new LinkedMultiValueMap<>();
            form.add("file", new HttpEntity<>(pngBytes, fileHeaders));

            String responseBody = beanllmClient.post()
                    .uri("/api/ocr/recognize?engine=paddleocr&language=auto")
                    .contentType(MediaType.MULTIPART_FORM_DATA)
                    .body(form)
                    .retrieve()
                    .body(String.class);

            BeanllmOcrResponse resp = objectMapper.readValue(responseBody, BeanllmOcrResponse.class);
            return resp.text() != null ? resp.text() : "";
        } catch (Exception e) {
            log.warn("beanllm OCR page {} failed: {}", pageIndex, e.getMessage());
            return "";
        }
    }

    private String extractWithTesseract(byte[] pdfBytes) {
        try (PDDocument doc = Loader.loadPDF(pdfBytes)) {
            PDFRenderer renderer = new PDFRenderer(doc);
            Tesseract tesseract = new Tesseract();
            if (!tessDataPath.isBlank()) {
                tesseract.setDatapath(tessDataPath);
            }
            tesseract.setLanguage(language);

            StringBuilder sb = new StringBuilder();
            for (int page = 0; page < doc.getNumberOfPages(); page++) {
                BufferedImage image = renderer.renderImageWithDPI(page, 300);
                String pageText = tesseract.doOCR(image);
                if (pageText != null && !pageText.isBlank()) {
                    sb.append(pageText).append("\n");
                }
            }
            String result = sb.toString().strip();
            log.debug("Tesseract OCR extracted {} chars from {} pages", result.length(), doc.getNumberOfPages());
            return result;
        } catch (ExceptionInInitializerError | NoClassDefFoundError | UnsatisfiedLinkError e) {
            log.warn("Tesseract native library not found — OCR skipped. Install tesseract-ocr to enable.");
            return "";
        } catch (Exception e) {
            log.warn("Tesseract OCR failed: {}", e.getMessage());
            return "";
        }
    }

    private String extractWithTextract(byte[] pdfBytes) {
        try (TextractClient client = TextractClient.builder()
                .region(Region.of(textractRegion))
                .build()) {

            AnalyzeDocumentResponse response = client.analyzeDocument(
                    AnalyzeDocumentRequest.builder()
                            .document(Document.builder()
                                    .bytes(SdkBytes.fromByteArray(pdfBytes))
                                    .build())
                            .featureTypesWithStrings("TABLES", "FORMS")
                            .build());

            String result = response.blocks().stream()
                    .filter(b -> b.blockType() == BlockType.LINE)
                    .map(Block::text)
                    .filter(Objects::nonNull)
                    .collect(Collectors.joining("\n"));

            log.debug("Textract OCR extracted {} chars", result.length());
            return result;
        } catch (Exception e) {
            log.error("AWS Textract OCR failed: {}", e.getMessage());
            return "";
        }
    }

    // ponytail: matches beanllm OCRResponse — text is the only field we use
    private record BeanllmOcrResponse(
            String text,
            float confidence,
            @JsonProperty("word_count") int wordCount
    ) {}

    private record UnlimitedOcrResponse(
            String text,
            @JsonProperty("page_count") int pageCount,
            String engine
    ) {}
}

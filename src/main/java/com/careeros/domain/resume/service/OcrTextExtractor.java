package com.careeros.domain.resume.service;

import lombok.extern.slf4j.Slf4j;
import net.sourceforge.tess4j.Tesseract;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.core.SdkBytes;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.textract.TextractClient;
import software.amazon.awssdk.services.textract.model.*;

import java.awt.image.BufferedImage;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * OCR fallback for scanned/image-based PDFs where PDFBox yields no text.
 *
 * Providers:
 *   tesseract (default) — uses local Tesseract binary; requires tesseract-ocr installed on the host.
 *   textract            — delegates to AWS Textract; uses the ambient AWS credential chain.
 *
 * Config:
 *   app.resume.ocr.provider        = tesseract | textract  (default: tesseract)
 *   app.resume.ocr.language        = eng+kor               (default: eng+kor, Tesseract only)
 *   app.resume.ocr.tesseract.data-path = /usr/share/tessdata (default: system default)
 *   app.resume.ocr.textract.region = us-east-1             (default: us-east-1, Textract only)
 */
@Component
@Slf4j
public class OcrTextExtractor {

    @Value("${app.resume.ocr.provider:tesseract}")
    private String provider;

    @Value("${app.resume.ocr.language:eng+kor}")
    private String language;

    @Value("${app.resume.ocr.tesseract.data-path:}")
    private String tessDataPath;

    @Value("${app.resume.ocr.textract.region:us-east-1}")
    private String textractRegion;

    public String extract(byte[] pdfBytes) {
        if (pdfBytes == null || pdfBytes.length == 0) return "";
        return switch (provider) {
            case "textract" -> extractWithTextract(pdfBytes);
            default -> extractWithTesseract(pdfBytes);
        };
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
}

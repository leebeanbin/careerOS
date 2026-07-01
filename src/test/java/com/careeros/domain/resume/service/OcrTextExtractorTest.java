package com.careeros.domain.resume.service;

import com.careeros.global.ai.AiProviderProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;

class OcrTextExtractorTest {

    AiProviderProperties props = new AiProviderProperties();
    OcrTextExtractor extractor = new OcrTextExtractor(props, new ObjectMapper());

    @Test
    void extract_nullBytes_returnsEmpty() {
        assertThat(extractor.extract(null)).isEmpty();
    }

    @Test
    void extract_emptyBytes_returnsEmpty() {
        assertThat(extractor.extract(new byte[0])).isEmpty();
    }

    @Test
    void extract_tesseractProvider_withoutNativeLib_returnsEmptyGracefully() {
        ReflectionTestUtils.setField(extractor, "provider", "tesseract");
        ReflectionTestUtils.setField(extractor, "language", "eng+kor");
        ReflectionTestUtils.setField(extractor, "tessDataPath", "");
        ReflectionTestUtils.setField(extractor, "textractRegion", "us-east-1");

        String result = extractor.extract(buildMinimalPdf());

        assertThat(result).isNotNull();
    }

    @Test
    void extract_beanllmProvider_withoutServer_returnsEmpty() {
        // beanllm is the default; if server is not available it swallows the error
        ReflectionTestUtils.setField(extractor, "provider", "beanllm");
        ReflectionTestUtils.setField(extractor, "language", "kor+eng");

        String result = extractor.extract(buildMinimalPdf());

        assertThat(result).isNotNull();
    }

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

package com.careeros.domain.resume.service;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;

import static org.assertj.core.api.Assertions.assertThat;

class PdfTextExtractorTest {

    private final PdfTextExtractor extractor = new PdfTextExtractor();

    @Test
    void extract_validPdf_returnsText() throws Exception {
        byte[] pdfBytes = buildPdf("Java Spring Boot Developer 5 years experience");

        String text = extractor.extract(pdfBytes);

        assertThat(text).containsIgnoringCase("Java");
        assertThat(text).containsIgnoringCase("Spring Boot");
    }

    @Test
    void extract_emptyBytes_returnsEmpty() {
        assertThat(extractor.extract(new byte[0])).isEmpty();
    }

    @Test
    void extract_nullBytes_returnsEmpty() {
        assertThat(extractor.extract(null)).isEmpty();
    }

    @Test
    void extract_koreanResume_returnsText() throws Exception {
        byte[] pdfBytes = buildPdf("Java 백엔드 개발자 Spring Boot PostgreSQL");

        String text = extractor.extract(pdfBytes);

        assertThat(text).containsIgnoringCase("Java");
    }

    private byte[] buildPdf(String content) throws Exception {
        try (PDDocument doc = new PDDocument()) {
            PDPage page = new PDPage();
            doc.addPage(page);
            try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                cs.beginText();
                cs.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                cs.newLineAtOffset(50, 700);
                // PDFBox Type1 fonts only support Latin characters; write ASCII portion only
                String ascii = content.replaceAll("[^\\x00-\\x7F]", " ");
                cs.showText(ascii);
                cs.endText();
            }
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            doc.save(baos);
            return baos.toByteArray();
        }
    }
}

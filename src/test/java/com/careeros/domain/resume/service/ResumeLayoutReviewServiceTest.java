package com.careeros.domain.resume.service;

import com.careeros.domain.resume.dto.ResumeDto;
import com.careeros.domain.resume.entity.Resume;
import com.careeros.domain.resume.repository.ResumeRepository;
import com.careeros.global.ai.AiStructuredExtractor;
import com.careeros.global.exception.DomainException;
import com.careeros.global.exception.ErrorCode;
import com.careeros.global.storage.FileStorage;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.ByteArrayOutputStream;
import java.lang.reflect.Field;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ResumeLayoutReviewServiceTest {

    @Mock ResumeRepository resumeRepository;
    @Mock FileStorage fileStorage;
    @Mock AiStructuredExtractor aiExtractor;
    @InjectMocks ResumeLayoutReviewServiceImpl service;

    @Test
    void review_notFound_throwsException() {
        when(resumeRepository.getByIdOrThrow("no-such"))
                .thenThrow(new DomainException(ErrorCode.RESUME_NOT_FOUND));

        assertThatThrownBy(() -> service.review("no-such", 1L))
                .isInstanceOf(DomainException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.RESUME_NOT_FOUND);
    }

    @Test
    void review_otherUsersResume_throwsForbidden() throws Exception {
        Resume resume = makeResume(1L, "storage/resume.pdf");
        when(resumeRepository.getByIdOrThrow("resume-1")).thenReturn(resume);

        assertThatThrownBy(() -> service.review("resume-1", 999L))
                .isInstanceOf(DomainException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.FORBIDDEN);
    }

    @Test
    void review_validOwner_returnsLayoutReview() throws Exception {
        Resume resume = makeResume(1L, "storage/resume.pdf");
        byte[] pdfBytes = buildMinimalPdf();
        ResumeDto.LayoutReviewResponse expected = new ResumeDto.LayoutReviewResponse(
                "resume-1", "GOOD",
                List.of("Clear structure"), List.of("More whitespace"),
                true, "gpt-4o"
        );

        when(resumeRepository.getByIdOrThrow("resume-1")).thenReturn(resume);
        when(fileStorage.retrieve("storage/resume.pdf")).thenReturn(pdfBytes);
        when(aiExtractor.reviewResumeLayout(any(), eq("resume-1"))).thenReturn(expected);

        ResumeDto.LayoutReviewResponse result = service.review("resume-1", 1L);

        assertThat(result.resumeId()).isEqualTo("resume-1");
        assertThat(result.overallRating()).isEqualTo("GOOD");
        assertThat(result.atsCompatible()).isTrue();
    }

    private Resume makeResume(Long userId, String storagePath) throws Exception {
        Resume r = Resume.create(userId, "resume.pdf", storagePath, 1024L);
        setField(r, "id", "resume-1");
        return r;
    }

    private static void setField(Object target, String name, Object value) throws Exception {
        Field f = target.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(target, value);
    }

    private byte[] buildMinimalPdf() throws Exception {
        try (PDDocument doc = new PDDocument()) {
            PDPage page = new PDPage();
            doc.addPage(page);
            try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                cs.beginText();
                cs.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                cs.newLineAtOffset(50, 700);
                cs.showText("Resume Layout Test");
                cs.endText();
            }
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            doc.save(baos);
            return baos.toByteArray();
        }
    }
}

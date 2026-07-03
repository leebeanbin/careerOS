package com.careeros.domain.resume.service;

import com.careeros.global.exception.DomainException;
import com.careeros.global.exception.ErrorCode;
import com.careeros.domain.resume.dto.ResumeDto;
import com.careeros.domain.resume.entity.Resume;
import com.careeros.domain.resume.repository.ResumeRepository;
import com.careeros.global.ai.AiStructuredExtractor;
import com.careeros.global.storage.FileStorage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.Base64;

@Service
@RequiredArgsConstructor
@Slf4j
public class ResumeLayoutReviewServiceImpl implements ResumeLayoutReviewService {

    private final ResumeRepository resumeRepository;
    private final FileStorage fileStorage;
    private final AiStructuredExtractor aiExtractor;

    @Override
    public ResumeDto.LayoutReviewResponse review(String resumeId, Long userId) {
        Resume resume = resumeRepository.getByIdOrThrow(resumeId);
        resume.assertOwnership(userId);

        byte[] pdfBytes = fileStorage.retrieve(resume.getStoragePath());
        String base64Image = renderFirstPageToBase64(pdfBytes, resumeId);
        return aiExtractor.reviewResumeLayout(base64Image, resumeId);
    }

    private String renderFirstPageToBase64(byte[] pdfBytes, String resumeId) {
        try (PDDocument doc = Loader.loadPDF(pdfBytes)) {
            PDFRenderer renderer = new PDFRenderer(doc);
            BufferedImage image = renderer.renderImageWithDPI(0, 150);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(image, "PNG", out);
            return Base64.getEncoder().encodeToString(out.toByteArray());
        } catch (Exception e) {
            log.warn("PDF render failed for resumeId={}: {}", resumeId, e.getMessage());
            throw new DomainException(ErrorCode.FILE_STORAGE_FAILED, "레이아웃 리뷰용 PDF 렌더링에 실패했습니다.");
        }
    }
}

package com.careeros.domain.resume.service;

import com.careeros.domain.resume.entity.Resume;
import com.careeros.domain.resume.entity.ResumeAnalysisResult;
import com.careeros.domain.resume.event.ResumeAnalysisFailedEvent;
import com.careeros.domain.resume.event.ResumeAnalyzedEvent;
import com.careeros.domain.resume.repository.ResumeRepository;
import com.careeros.global.ai.AiStructuredExtractor;
import com.careeros.global.exception.DomainException;
import com.careeros.global.lock.DistributedLock;
import com.careeros.global.storage.FileStorage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Slf4j
public class ResumeAnalysisServiceImpl implements ResumeAnalysisService {

    private final ResumeRepository resumeRepository;
    private final AiStructuredExtractor aiExtractor;
    private final PdfTextExtractor pdfTextExtractor;
    private final OcrTextExtractor ocrTextExtractor;
    private final ResumeAnalysisValidator validator;
    private final ApplicationEventPublisher eventPublisher;
    private final FileStorage fileStorage;

    // TODO [P2]: @Transactional + AI API call (30s+) holds a DB connection for the full duration.
    //  Extract aiExtractor.analyzeResume() outside the transaction: retrieve+analyze first, then open
    //  a short transaction to save results. Also verify @DistributedLock is the outer AOP interceptor.
    @Override
    @Transactional
    @DistributedLock(key = "'lock:resume-analysis:' + #userId + ':' + #resumeId", leaseTime = 30000)
    public void analyze(Long userId, String resumeId) {
        Resume resume = resumeRepository.getByIdOrThrow(resumeId);
        resume.assertOwnership(userId);
        resume.startAnalysis();
        resumeRepository.save(resume);

        try {
            String text = extractText(resume.getStoragePath());
            ResumeAnalysisResult result = aiExtractor.analyzeResume(text);
            validator.validate(result);
            resume.markAnalyzed(result);
            resumeRepository.save(resume);
            eventPublisher.publishEvent(new ResumeAnalyzedEvent(userId, resumeId));
            log.info("Resume analysis succeeded: resumeId={}", resumeId);
        } catch (DomainException e) {
            log.warn("Resume analysis failed (domain): resumeId={} code={}", resumeId, e.getErrorCode());
            resume.markFailed(e.getMessage());
            resumeRepository.save(resume);
            eventPublisher.publishEvent(new ResumeAnalysisFailedEvent(userId, resumeId, e.getMessage()));
        } catch (Exception e) {
            log.error("Resume analysis failed (unexpected): resumeId={}", resumeId, e);
            resume.markFailed("예상치 못한 오류가 발생했습니다.");
            resumeRepository.save(resume);
            eventPublisher.publishEvent(new ResumeAnalysisFailedEvent(userId, resumeId, e.getMessage()));
        }
    }

    private String extractText(String storagePath) {
        byte[] bytes = fileStorage.retrieve(storagePath);
        String text = pdfTextExtractor.extract(bytes);
        if (text.isBlank()) {
            text = ocrTextExtractor.extract(bytes);
        }
        return text;
    }
}

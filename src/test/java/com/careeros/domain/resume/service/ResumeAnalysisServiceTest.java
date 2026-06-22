package com.careeros.domain.resume.service;

import com.careeros.domain.resume.entity.Resume;
import com.careeros.domain.resume.entity.ResumeAnalysisResult;
import com.careeros.domain.resume.entity.ResumeStatus;
import com.careeros.domain.resume.event.ResumeAnalysisFailedEvent;
import com.careeros.domain.resume.event.ResumeAnalyzedEvent;
import com.careeros.domain.resume.repository.ResumeRepository;
import com.careeros.global.ai.AiStructuredExtractor;
import com.careeros.global.exception.DomainException;
import com.careeros.global.exception.ErrorCode;
import com.careeros.global.storage.FileStorage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.lang.reflect.Field;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ResumeAnalysisServiceTest {

    @Mock ResumeRepository resumeRepository;
    @Mock AiStructuredExtractor aiExtractor;
    @Mock PdfTextExtractor pdfTextExtractor;
    @Mock OcrTextExtractor ocrTextExtractor;
    @Mock ResumeAnalysisValidator validator;
    @Mock ApplicationEventPublisher eventPublisher;
    @Mock FileStorage fileStorage;
    // LockManager is NOT injected here — @DistributedLock AOP does not run in unit tests
    @InjectMocks ResumeAnalysisServiceImpl analysisService;

    @Test
    void analyze_success_publishesAnalyzedEvent() {
        Resume resume = Resume.create(1L, "cv.pdf", "path/cv.pdf", 100L);
        setId(resume, "r1");

        when(resumeRepository.getByIdOrThrow("r1")).thenReturn(resume);
        doAnswer(inv -> inv.getArgument(0)).when(resumeRepository).save(any());
        when(fileStorage.retrieve(any())).thenReturn(new byte[0]);
        when(pdfTextExtractor.extract(any())).thenReturn("");
        when(aiExtractor.analyzeResume(any())).thenReturn(ResumeAnalysisResult.stub());

        analysisService.analyze(1L, "r1");

        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        verify(eventPublisher, atLeastOnce()).publishEvent(captor.capture());

        boolean hasAnalyzedEvent = captor.getAllValues().stream()
                .anyMatch(e -> e instanceof ResumeAnalyzedEvent);
        assertThat(hasAnalyzedEvent).isTrue();
        assertThat(resume.getStatus()).isEqualTo(ResumeStatus.ANALYZED);
    }

    @Test
    void analyze_aiFailure_publishesFailedEventAndDoesNotCorruptGraph() {
        Resume resume = Resume.create(1L, "cv.pdf", "path/cv.pdf", 100L);
        setId(resume, "r1");

        when(resumeRepository.getByIdOrThrow("r1")).thenReturn(resume);
        doAnswer(inv -> inv.getArgument(0)).when(resumeRepository).save(any());
        when(fileStorage.retrieve(any())).thenReturn(new byte[0]);
        when(pdfTextExtractor.extract(any())).thenReturn("");
        when(aiExtractor.analyzeResume(any()))
                .thenThrow(new DomainException(ErrorCode.RESUME_ANALYSIS_FAILED, "AI 실패"));

        analysisService.analyze(1L, "r1");

        assertThat(resume.getStatus()).isEqualTo(ResumeStatus.FAILED);
        assertThat(resume.getAnalysisResult()).isNull();  // graph-feeding result must not be set on failure

        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        verify(eventPublisher, atLeastOnce()).publishEvent(captor.capture());
        boolean hasFailedEvent = captor.getAllValues().stream()
                .anyMatch(e -> e instanceof ResumeAnalysisFailedEvent);
        assertThat(hasFailedEvent).isTrue();
    }

    private void setId(Resume r, String id) {
        try {
            Field f = Resume.class.getDeclaredField("id");
            f.setAccessible(true);
            f.set(r, id);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}

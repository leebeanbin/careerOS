package com.careeros.domain.resume.service;

import com.careeros.domain.resume.entity.Resume;
import com.careeros.domain.resume.entity.ResumeAnalysisResult;
import com.careeros.domain.resume.entity.ResumeStatus;
import com.careeros.domain.resume.dto.ResumeDto;
import com.careeros.domain.resume.event.ResumeAnalyzedEvent;
import com.careeros.domain.resume.event.ResumeUploadedEvent;
import com.careeros.domain.resume.repository.ResumeRepository;
import com.careeros.global.exception.DomainException;
import com.careeros.global.exception.ErrorCode;
import com.careeros.global.storage.FileStorage;
import com.careeros.global.storage.StoredFile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;

import java.lang.reflect.Field;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ResumeServiceTest {

    @Mock ResumeRepository resumeRepository;
    @Mock FileStorage fileStorage;
    @Mock ApplicationEventPublisher eventPublisher;
    @InjectMocks ResumeServiceImpl resumeService;

    @Test
    void uploadResume_validPdf_queuesUploadedEvent() {
        when(fileStorage.store(any(), any(), any(), any(), any()))
                .thenReturn(new StoredFile("resumes/1/20260101-abc.pdf", "application/pdf", 100L));
        doAnswer(inv -> {
            Resume r = inv.getArgument(0);
            setId(r, "resume-123");
            return r;
        }).when(resumeRepository).save(any());

        MockMultipartFile file = new MockMultipartFile(
                "file", "cv.pdf", MediaType.APPLICATION_PDF_VALUE, "pdf-data".getBytes());

        var result = resumeService.uploadResume(1L, file);

        assertThat(result.status()).isEqualTo(ResumeStatus.UPLOADED);
        assertThat(result.analysisQueued()).isTrue();

        ArgumentCaptor<ResumeUploadedEvent> captor = ArgumentCaptor.forClass(ResumeUploadedEvent.class);
        verify(eventPublisher).publishEvent(captor.capture());
        assertThat(captor.getValue().userId()).isEqualTo(1L);
    }

    @Test
    void uploadResume_emptyFile_throwsInvalidRequest() {
        MockMultipartFile empty = new MockMultipartFile(
                "file", "empty.pdf", MediaType.APPLICATION_PDF_VALUE, new byte[0]);

        assertThatThrownBy(() -> resumeService.uploadResume(1L, empty))
                .isInstanceOf(DomainException.class)
                .satisfies(e -> assertThat(((DomainException) e).getErrorCode())
                        .isEqualTo(ErrorCode.INVALID_REQUEST));
    }

    @Test
    void uploadResume_wrongContentType_throwsInvalidResumeFormat() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "doc.docx", "application/msword", "word".getBytes());

        assertThatThrownBy(() -> resumeService.uploadResume(1L, file))
                .isInstanceOf(DomainException.class)
                .satisfies(e -> assertThat(((DomainException) e).getErrorCode())
                        .isEqualTo(ErrorCode.INVALID_RESUME_FORMAT));
    }

    @Test
    void setActive_nonAnalyzedResume_throwsInvalidResumeStatus() {
        Resume uploaded = Resume.create(1L, "cv.pdf", "path/cv.pdf", 100L);
        setId(uploaded, "r1");

        when(resumeRepository.getByIdOrThrow("r1")).thenReturn(uploaded);

        assertThatThrownBy(() -> resumeService.setActive(1L, "r1"))
                .isInstanceOf(DomainException.class)
                .satisfies(e -> assertThat(((DomainException) e).getErrorCode())
                        .isEqualTo(ErrorCode.INVALID_RESUME_STATUS));
    }

    @Test
    void setActive_analyzedResume_activatesAndDeactivatesOthers() {
        Resume toActivate = Resume.create(1L, "cv.pdf", "path/cv.pdf", 100L);
        toActivate.markAnalyzed(ResumeAnalysisResult.stub());
        setId(toActivate, "r-new");

        Resume otherActive = Resume.create(1L, "old.pdf", "path/old.pdf", 100L);
        otherActive.markAnalyzed(ResumeAnalysisResult.stub());
        otherActive.activate();
        setId(otherActive, "r-old");

        when(resumeRepository.getByIdOrThrow("r-new")).thenReturn(toActivate);
        doAnswer(inv -> inv.getArgument(0)).when(resumeRepository).save(any());

        var result = resumeService.setActive(1L, "r-new");

        assertThat(result.active()).isTrue();
        verify(resumeRepository).deactivateAllByUserIdExcept(1L, "r-new");
    }

    @Test
    void confirmProfile_valid_saves_and_publishes_ResumeAnalyzedEvent() {
        Resume resume = Resume.create(1L, "cv.pdf", "path/cv.pdf", 100L);
        resume.markNeedsReview(ResumeAnalysisResult.stub());
        setId(resume, "r1");

        when(resumeRepository.getByIdOrThrow("r1")).thenReturn(resume);
        doAnswer(inv -> inv.getArgument(0)).when(resumeRepository).save(any());

        var basics = new ResumeAnalysisResult.Basics("홍길동", "hong@test.com", null, null, null, null);
        var req = new ResumeDto.ProfileUpdateRequest(basics, List.of(), List.of(), List.of());

        var result = resumeService.confirmProfile(1L, "r1", req);

        assertThat(result.status()).isEqualTo(ResumeStatus.ANALYZED);
        assertThat(result.basics()).isNotNull();
        assertThat(result.basics().name()).isEqualTo("홍길동");

        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        verify(eventPublisher, atLeastOnce()).publishEvent(captor.capture());
        assertThat(captor.getAllValues()).anyMatch(e -> e instanceof ResumeAnalyzedEvent);
    }

    @Test
    void confirmProfile_wrong_owner_throws_FORBIDDEN() {
        Resume resume = Resume.create(1L, "cv.pdf", "path/cv.pdf", 100L);
        resume.markNeedsReview(ResumeAnalysisResult.stub());
        setId(resume, "r1");

        when(resumeRepository.getByIdOrThrow("r1")).thenReturn(resume);

        var basics = new ResumeAnalysisResult.Basics("홍길동", "hong@test.com", null, null, null, null);
        var req = new ResumeDto.ProfileUpdateRequest(basics, List.of(), List.of(), List.of());

        assertThatThrownBy(() -> resumeService.confirmProfile(999L, "r1", req))
                .isInstanceOf(DomainException.class)
                .satisfies(e -> assertThat(((DomainException) e).getErrorCode())
                        .isEqualTo(ErrorCode.FORBIDDEN));
    }

    @Test
    void confirmProfile_not_NEEDS_REVIEW_throws_INVALID_RESUME_STATUS() {
        Resume resume = Resume.create(1L, "cv.pdf", "path/cv.pdf", 100L);
        setId(resume, "r1");

        when(resumeRepository.getByIdOrThrow("r1")).thenReturn(resume);

        var basics = new ResumeAnalysisResult.Basics("홍길동", "hong@test.com", null, null, null, null);
        var req = new ResumeDto.ProfileUpdateRequest(basics, List.of(), List.of(), List.of());

        assertThatThrownBy(() -> resumeService.confirmProfile(1L, "r1", req))
                .isInstanceOf(DomainException.class)
                .satisfies(e -> assertThat(((DomainException) e).getErrorCode())
                        .isEqualTo(ErrorCode.INVALID_RESUME_STATUS));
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

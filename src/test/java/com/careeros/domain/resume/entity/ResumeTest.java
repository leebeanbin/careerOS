package com.careeros.domain.resume.entity;

import com.careeros.global.exception.DomainException;
import com.careeros.global.exception.ErrorCode;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ResumeTest {

    private Resume createResume() {
        Resume r = Resume.create(1L, "cv.pdf", "path/cv.pdf", 100L);
        setId(r, "r1");
        return r;
    }

    @Test
    void markNeedsReview_transitions_status_to_NEEDS_REVIEW() {
        Resume resume = createResume();

        resume.markNeedsReview(ResumeAnalysisResult.stub());

        assertThat(resume.getStatus()).isEqualTo(ResumeStatus.NEEDS_REVIEW);
    }

    @Test
    void markNeedsReview_stores_draft_analysis_result() {
        Resume resume = createResume();
        var result = ResumeAnalysisResult.stub();

        resume.markNeedsReview(result);

        assertThat(resume.getAnalysisResult()).isNotNull();
        assertThat(resume.getAnalysisResult().getBasics()).isNotNull();
    }

    @Test
    void confirm_from_NEEDS_REVIEW_transitions_to_ANALYZED() {
        Resume resume = createResume();
        resume.markNeedsReview(ResumeAnalysisResult.stub());

        resume.confirm(ResumeAnalysisResult.stub());

        assertThat(resume.getStatus()).isEqualTo(ResumeStatus.ANALYZED);
    }

    @Test
    void confirm_from_ANALYZED_throws_INVALID_RESUME_STATUS() {
        Resume resume = createResume();
        resume.markAnalyzed(ResumeAnalysisResult.stub());

        assertThatThrownBy(() -> resume.confirm(ResumeAnalysisResult.stub()))
                .isInstanceOf(DomainException.class)
                .satisfies(e -> assertThat(((DomainException) e).getErrorCode())
                        .isEqualTo(ErrorCode.INVALID_RESUME_STATUS));
    }

    @Test
    void confirm_from_UPLOADED_throws_INVALID_RESUME_STATUS() {
        Resume resume = createResume();

        assertThatThrownBy(() -> resume.confirm(ResumeAnalysisResult.stub()))
                .isInstanceOf(DomainException.class)
                .satisfies(e -> assertThat(((DomainException) e).getErrorCode())
                        .isEqualTo(ErrorCode.INVALID_RESUME_STATUS));
    }

    @Test
    void activate_from_NEEDS_REVIEW_throws_INVALID_RESUME_STATUS() {
        Resume resume = createResume();
        resume.markNeedsReview(ResumeAnalysisResult.stub());

        assertThatThrownBy(resume::activate)
                .isInstanceOf(DomainException.class)
                .satisfies(e -> assertThat(((DomainException) e).getErrorCode())
                        .isEqualTo(ErrorCode.INVALID_RESUME_STATUS));
    }

    @Test
    void activate_from_ANALYZED_succeeds() {
        Resume resume = createResume();
        resume.markAnalyzed(ResumeAnalysisResult.stub());

        resume.activate();

        assertThat(resume.isActive()).isTrue();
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

package com.careeros.domain.resume.service;

import com.careeros.domain.resume.entity.ResumeAnalysisResult;
import com.careeros.global.ai.AiCallException;
import com.careeros.global.ai.AiFailureType;
import com.careeros.global.exception.DomainException;
import com.careeros.global.exception.ErrorCode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.assertThatCode;

class ResumeAnalysisValidatorTest {

    ResumeAnalysisValidator validator;

    @BeforeEach
    void setUp() {
        validator = new ResumeAnalysisValidator(new ObjectMapper());
    }

    @Test
    void validateRawJson_missing_basics_key_throws_SCHEMA_VALIDATION_FAILED() {
        String json = """
                {"extractedSkillNames": ["Java"], "workExperiences": []}
                """;

        assertThatThrownBy(() -> validator.validateRawJson(json))
                .isInstanceOf(AiCallException.class)
                .satisfies(e -> assertThat(((AiCallException) e).getFailureType())
                        .isEqualTo(AiFailureType.SCHEMA_VALIDATION_FAILED));
    }

    @Test
    void validateRawJson_valid_json_with_basics_does_not_throw() {
        String json = """
                {
                  "basics": {"name": "홍길동", "email": "hong@test.com"},
                  "extractedSkillNames": ["Java"],
                  "workExperiences": []
                }
                """;

        assertThatCode(() -> validator.validateRawJson(json)).doesNotThrowAnyException();
    }

    @Test
    void validate_null_basics_throws_RESUME_ANALYSIS_FAILED() {
        ResumeAnalysisResult result = ResumeAnalysisResult.of(
                null, List.of("Java"), List.of(), List.of(), List.of(), List.of());

        assertThatThrownBy(() -> validator.validate(result))
                .isInstanceOf(DomainException.class)
                .satisfies(e -> assertThat(((DomainException) e).getErrorCode())
                        .isEqualTo(ErrorCode.RESUME_ANALYSIS_FAILED));
    }

    @Test
    void validate_blank_name_in_basics_throws_RESUME_ANALYSIS_FAILED() {
        var basics = new ResumeAnalysisResult.Basics("  ", "hong@test.com", null, null, null, null);
        ResumeAnalysisResult result = ResumeAnalysisResult.of(
                basics, List.of("Java"), List.of(), List.of(), List.of(), List.of());

        assertThatThrownBy(() -> validator.validate(result))
                .isInstanceOf(DomainException.class)
                .satisfies(e -> assertThat(((DomainException) e).getErrorCode())
                        .isEqualTo(ErrorCode.RESUME_ANALYSIS_FAILED));
    }

    @Test
    void validate_valid_result_with_basics_does_not_throw() {
        var basics = new ResumeAnalysisResult.Basics("홍길동", "hong@test.com", null, null, null, null);
        ResumeAnalysisResult result = ResumeAnalysisResult.of(
                basics, List.of("Java"), List.of(), List.of(), List.of(), List.of());

        assertThatCode(() -> validator.validate(result)).doesNotThrowAnyException();
    }
}

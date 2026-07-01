package com.careeros.domain.resume.service;

import com.careeros.domain.resume.entity.ResumeAnalysisResult;
import com.careeros.global.ai.AiFailureType;
import com.careeros.global.ai.AiCallException;
import com.careeros.global.exception.DomainException;
import com.careeros.global.exception.ErrorCode;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class ResumeAnalysisValidator {

    private final ObjectMapper objectMapper;

    /**
     * Validates raw AI JSON output against the resume extraction schema
     * before deserializing into ResumeAnalysisResult.
     * Throws AiCallException(SCHEMA_VALIDATION_FAILED) on schema violations.
     */
    public void validateRawJson(String rawJson) {
        if (rawJson == null || rawJson.isBlank()) {
            throw new AiCallException(AiFailureType.INVALID_JSON, "resume-extraction", "raw JSON이 없거나 비어있습니다.");
        }
        try {
            JsonNode root = objectMapper.readTree(rawJson);
            for (String requiredKey : ResumeExtractionSchema.REQUIRED_KEYS) {
                if (!root.has(requiredKey)) {
                    log.warn("Resume extraction schema violation: missing required key '{}'", requiredKey);
                    throw new AiCallException(AiFailureType.SCHEMA_VALIDATION_FAILED, "resume-extraction", "필수 필드 누락: " + requiredKey);
                }
            }
            JsonNode skills = root.get("extractedSkillNames");
            if (skills == null || !skills.isArray() || skills.isEmpty()) {
                throw new AiCallException(AiFailureType.SCHEMA_VALIDATION_FAILED, "resume-extraction", "extractedSkillNames 배열이 비어있습니다.");
            }
        } catch (AiCallException e) {
            throw e;
        } catch (Exception e) {
            log.warn("Resume extraction raw JSON parse failed: {}", e.getMessage());
            throw new AiCallException(AiFailureType.INVALID_JSON, "resume-extraction", "raw JSON이 없거나 비어있습니다.");
        }
    }

    /** Field-level validation on the deserialized result. */
    public void validate(ResumeAnalysisResult result) {
        if (result == null) {
            throw new DomainException(ErrorCode.RESUME_ANALYSIS_FAILED, "AI 추출 결과가 없습니다.");
        }
        if (result.getBasics() == null) {
            throw new DomainException(ErrorCode.RESUME_ANALYSIS_FAILED, "기본 정보(이름/이메일)를 추출할 수 없습니다.");
        }
        if (result.getBasics().name() == null || result.getBasics().name().isBlank()) {
            throw new DomainException(ErrorCode.RESUME_ANALYSIS_FAILED, "이력서에서 이름을 추출할 수 없습니다.");
        }
        if (result.getExtractedSkillNames() == null || result.getExtractedSkillNames().isEmpty()) {
            throw new DomainException(ErrorCode.RESUME_ANALYSIS_FAILED, "스킬 정보를 추출할 수 없습니다.");
        }
        if (result.getWorkExperiences() == null) {
            throw new DomainException(ErrorCode.RESUME_ANALYSIS_FAILED, "경력 정보를 추출할 수 없습니다.");
        }
        for (ResumeAnalysisResult.WorkExperience exp : result.getWorkExperiences()) {
            if (exp.companyName() == null || exp.companyName().isBlank()) {
                throw new DomainException(ErrorCode.RESUME_ANALYSIS_FAILED, "경력의 회사명이 누락되었습니다.");
            }
            if (exp.title() == null || exp.title().isBlank()) {
                throw new DomainException(ErrorCode.RESUME_ANALYSIS_FAILED, "경력의 직함이 누락되었습니다.");
            }
        }
    }
}

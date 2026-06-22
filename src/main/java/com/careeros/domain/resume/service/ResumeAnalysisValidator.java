package com.careeros.domain.resume.service;

import com.careeros.domain.resume.entity.ResumeAnalysisResult;
import com.careeros.global.exception.DomainException;
import com.careeros.global.exception.ErrorCode;
import org.springframework.stereotype.Component;

@Component
public class ResumeAnalysisValidator {

    public void validate(ResumeAnalysisResult result) {
        if (result == null) {
            throw new DomainException(ErrorCode.RESUME_ANALYSIS_FAILED, "AI 추출 결과가 없습니다.");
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

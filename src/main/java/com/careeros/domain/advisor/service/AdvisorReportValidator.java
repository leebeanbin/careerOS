package com.careeros.domain.advisor.service;

import com.careeros.global.ai.AdvisorReportPayload;
import com.careeros.global.exception.DomainException;
import com.careeros.global.exception.ErrorCode;
import org.springframework.stereotype.Component;

@Component
public class AdvisorReportValidator {

    public void validate(AdvisorReportPayload payload) {
        if (payload == null) {
            throw new DomainException(ErrorCode.ADVISOR_REPORT_GENERATION_FAILED, "AI 리포트 페이로드가 없습니다.");
        }
        if (payload.headline() == null || payload.headline().isBlank()) {
            throw new DomainException(ErrorCode.ADVISOR_REPORT_GENERATION_FAILED, "리포트 헤드라인이 없습니다.");
        }
        if (payload.summary() == null || payload.summary().isBlank()) {
            throw new DomainException(ErrorCode.ADVISOR_REPORT_GENERATION_FAILED, "리포트 요약이 없습니다.");
        }
    }
}

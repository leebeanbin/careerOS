package com.careeros.global.exception;

import org.springframework.http.HttpStatus;

public enum ErrorCode {
    // Common
    INVALID_REQUEST("E001", "요청값이 올바르지 않습니다.", HttpStatus.BAD_REQUEST),
    UNAUTHORIZED("E002", "인증이 필요합니다.", HttpStatus.UNAUTHORIZED),
    FORBIDDEN("E003", "접근 권한이 없습니다.", HttpStatus.FORBIDDEN),
    RESOURCE_NOT_FOUND("E004", "요청한 리소스를 찾을 수 없습니다.", HttpStatus.NOT_FOUND),
    INTERNAL_SERVER_ERROR("E999", "서버 내부 오류입니다.", HttpStatus.INTERNAL_SERVER_ERROR),
    EXTERNAL_API_FAILED("E502", "외부 API 호출에 실패했습니다.", HttpStatus.BAD_GATEWAY),
    // Candidate & Resume
    CANDIDATE_NOT_FOUND("C001", "후보자 정보를 찾을 수 없습니다.", HttpStatus.NOT_FOUND),
    RESUME_NOT_FOUND("C002", "이력서를 찾을 수 없습니다.", HttpStatus.NOT_FOUND),
    INVALID_RESUME_STATUS("C003", "이력서 상태가 올바르지 않습니다.", HttpStatus.UNPROCESSABLE_ENTITY),
    INVALID_RESUME_FORMAT("C004", "PDF 형식의 파일만 업로드할 수 있습니다.", HttpStatus.BAD_REQUEST),
    RESUME_TOO_LARGE("C005", "이력서 파일 크기는 10MB를 초과할 수 없습니다.", HttpStatus.BAD_REQUEST),
    FILE_STORAGE_FAILED("C006", "파일 저장에 실패했습니다.", HttpStatus.INTERNAL_SERVER_ERROR),
    RESUME_ANALYSIS_FAILED("C008", "이력서 분석에 실패했습니다.", HttpStatus.UNPROCESSABLE_ENTITY),
    // GitHub
    GITHUB_NOT_CONNECTED("G001", "GitHub 연결이 되어 있지 않습니다.", HttpStatus.NOT_FOUND),
    GITHUB_SYNC_NOT_FOUND("G002", "GitHub 동기화 정보를 찾을 수 없습니다.", HttpStatus.NOT_FOUND),
    GITHUB_SYNC_ALREADY_RUNNING("G004", "이미 진행 중인 GitHub 동기화가 있습니다.", HttpStatus.CONFLICT),
    // Job
    JOB_NOT_FOUND("J001", "공고를 찾을 수 없습니다.", HttpStatus.NOT_FOUND),
    // Match
    MATCH_NOT_FOUND("M001", "매칭 결과를 찾을 수 없습니다.", HttpStatus.NOT_FOUND),
    // Advisor
    ADVISOR_REPORT_NOT_FOUND("A001", "어드바이저 리포트를 찾을 수 없습니다.", HttpStatus.NOT_FOUND),
    ADVISOR_REPORT_GENERATION_FAILED("A002", "어드바이저 리포트 생성에 실패했습니다.", HttpStatus.UNPROCESSABLE_ENTITY),
    ADVISOR_REPORT_ALREADY_GENERATING("A003", "이미 리포트 생성이 진행 중입니다.", HttpStatus.CONFLICT),
    // Notification
    NOTIFICATION_NOT_FOUND("N001", "알림을 찾을 수 없습니다.", HttpStatus.NOT_FOUND),
    // SavedJob
    SAVED_JOB_NOT_FOUND("SJ001", "저장된 공고를 찾을 수 없습니다.", HttpStatus.NOT_FOUND),
    SAVED_JOB_ALREADY_EXISTS("SJ002", "이미 저장된 공고입니다.", HttpStatus.CONFLICT),
    // System
    AI_CALL_FAILED("SYS002", "AI 호출에 실패했습니다.", HttpStatus.BAD_GATEWAY);

    private final String code;
    private final String message;
    private final HttpStatus httpStatus;

    ErrorCode(String code, String message, HttpStatus httpStatus) {
        this.code = code;
        this.message = message;
        this.httpStatus = httpStatus;
    }

    public String getCode() { return code; }
    public String getMessage() { return message; }
    public HttpStatus getHttpStatus() { return httpStatus; }
}

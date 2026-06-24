package com.careeros.domain.audit.dto;

import com.careeros.global.common.CursorRequest;

public record AuditSearchQuery(
        String useCase,
        Boolean success,
        CursorRequest cursorRequest
) {
    public static AuditSearchQuery of(String useCase, Boolean success, String cursor, Integer size) {
        return new AuditSearchQuery(useCase, success, CursorRequest.of(cursor, size));
    }
}

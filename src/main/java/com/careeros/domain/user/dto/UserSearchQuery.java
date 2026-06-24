package com.careeros.domain.user.dto;

import com.careeros.domain.user.entity.UserStatus;
import com.careeros.global.common.CursorRequest;

public record UserSearchQuery(
        String keyword,
        UserStatus status,
        CursorRequest cursorRequest
) {
    public static UserSearchQuery of(String keyword, UserStatus status, String cursor, Integer size) {
        return new UserSearchQuery(keyword, status, CursorRequest.of(cursor, size));
    }
}

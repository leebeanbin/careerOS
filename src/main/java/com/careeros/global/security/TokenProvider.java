package com.careeros.global.security;

import com.careeros.domain.user.entity.UserRole;

public interface TokenProvider {
    String generateToken(Long userId, UserRole role);
    Long parseUserId(String token);
    UserRole parseUserRole(String token);
    boolean validateToken(String token);
}

package com.careeros.global.security;

public interface TokenProvider {
    String generateToken(Long userId);
    Long parseUserId(String token);
    boolean validateToken(String token);
}

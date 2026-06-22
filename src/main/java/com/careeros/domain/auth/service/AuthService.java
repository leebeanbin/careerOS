package com.careeros.domain.auth.service;

import com.careeros.domain.auth.dto.AuthDto;
import jakarta.servlet.http.HttpServletResponse;

public interface AuthService {
    AuthDto.SignupResponse signup(AuthDto.SignupRequest request);
    AuthDto.LoginResponse login(AuthDto.LoginRequest request, HttpServletResponse response);
    AuthDto.TokenResponse reissue(String refreshToken, HttpServletResponse response);
    void logout(Long userId, HttpServletResponse response);
}

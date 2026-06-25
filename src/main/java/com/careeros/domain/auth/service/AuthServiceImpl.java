package com.careeros.domain.auth.service;

import com.careeros.domain.auth.dto.AuthDto;
import com.careeros.domain.user.entity.User;
import com.careeros.domain.user.entity.UserStatus;
import com.careeros.domain.user.event.UserCreatedEvent;
import com.careeros.domain.user.repository.UserRepository;
import com.careeros.global.exception.DomainException;
import com.careeros.global.exception.ErrorCode;
import com.careeros.global.security.JwtTokenProvider;
import com.careeros.global.security.RedisTokenRepository;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
@Slf4j
public class AuthServiceImpl implements AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider tokenProvider;
    private final RedisTokenRepository redisTokenRepository;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    public AuthDto.SignupResponse signup(AuthDto.SignupRequest request) {
        if (userRepository.existsByEmailAndStatusNot(request.email(), UserStatus.DEACTIVATED)) {
            throw new DomainException(ErrorCode.INVALID_REQUEST, "이미 사용 중인 이메일입니다.");
        }
        String hashedPassword = passwordEncoder.encode(request.password());
        User user = User.create(request.email(), hashedPassword, request.name());
        User saved = userRepository.save(user);
        eventPublisher.publishEvent(new UserCreatedEvent(saved.getId()));
        return AuthDto.SignupResponse.from(saved);
    }

    @Override
    public AuthDto.LoginResponse login(AuthDto.LoginRequest request, HttpServletResponse response) {
        User user = userRepository.findByEmail(request.email())
                .orElseThrow(() -> new DomainException(ErrorCode.UNAUTHORIZED, "이메일 또는 비밀번호가 올바르지 않습니다."));

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new DomainException(ErrorCode.UNAUTHORIZED, "이메일 또는 비밀번호가 올바르지 않습니다.");
        }

        String accessToken  = tokenProvider.generateToken(user.getId(), user.getRole());
        String refreshToken = UUID.randomUUID().toString();

        redisTokenRepository.saveAccessToken(user.getId(), accessToken);
        redisTokenRepository.saveRefreshToken(user.getId(), refreshToken);

        setRefreshTokenCookie(response, refreshToken);

        return AuthDto.LoginResponse.of(user, accessToken);
    }

    @Override
    public AuthDto.TokenResponse reissue(String refreshToken, HttpServletResponse response) {
        if (refreshToken == null || refreshToken.isBlank()) {
            throw new DomainException(ErrorCode.UNAUTHORIZED, "Refresh token이 없습니다.");
        }

        Long userId = findUserIdByRefreshToken(refreshToken);
        if (!redisTokenRepository.isRefreshTokenValid(userId, refreshToken)) {
            throw new DomainException(ErrorCode.UNAUTHORIZED, "유효하지 않은 Refresh token입니다.");
        }

        User user = userRepository.getByIdOrThrow(userId);
        String newAccessToken  = tokenProvider.generateToken(userId, user.getRole());
        String newRefreshToken = UUID.randomUUID().toString();

        // TODO [P1]: token rotation race — two concurrent requests with the same refreshToken both
        //  pass isRefreshTokenValid, the second delete/save invalidates the first new token → silent logout.
        //  Fix: atomic Lua script for check-and-rotate (SET NX old-token → delete → save new).
        redisTokenRepository.saveAccessToken(userId, newAccessToken);
        redisTokenRepository.deleteRefreshToken(userId);
        redisTokenRepository.saveRefreshToken(userId, newRefreshToken);

        setRefreshTokenCookie(response, newRefreshToken);

        return AuthDto.TokenResponse.of(newAccessToken);
    }

    @Override
    public void logout(Long userId, HttpServletResponse response) {
        redisTokenRepository.deleteAll(userId);

        ResponseCookie expired = ResponseCookie.from("refreshToken", "")
                .httpOnly(true).secure(true).sameSite("Strict")
                .maxAge(Duration.ZERO).path("/").build();
        response.addHeader(HttpHeaders.SET_COOKIE, expired.toString());
    }

    private void setRefreshTokenCookie(HttpServletResponse response, String refreshToken) {
        ResponseCookie cookie = ResponseCookie.from("refreshToken", refreshToken)
                .httpOnly(true).secure(true).sameSite("Strict")
                .maxAge(Duration.ofDays(7)).path("/").build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    private Long findUserIdByRefreshToken(String refreshToken) {
        Long userId = redisTokenRepository.findUserIdByRefreshToken(refreshToken);
        if (userId == null) {
            throw new DomainException(ErrorCode.UNAUTHORIZED, "유효하지 않은 Refresh token입니다.");
        }
        return userId;
    }
}

package com.careeros.domain.auth.dto;

import com.careeros.domain.user.entity.User;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class AuthDto {

    public record SignupRequest(
            @NotBlank @Email String email,
            @NotBlank @Size(min = 8, max = 72) String password,
            @NotBlank @Size(max = 100) String name
    ) {}

    public record SignupResponse(
            Long userId,
            String email,
            String name
    ) {
        public static SignupResponse from(User user) {
            return new SignupResponse(user.getId(), user.getEmail(), user.getName());
        }
    }

    public record LoginRequest(
            @NotBlank @Email String email,
            @NotBlank String password
    ) {}

    public record LoginResponse(
            Long userId,
            String name,
            String role,
            String accessToken
    ) {
        public static LoginResponse of(User user, String accessToken) {
            return new LoginResponse(user.getId(), user.getName(), user.getRole().name(), accessToken);
        }
    }

    public record TokenResponse(
            String accessToken
    ) {
        public static TokenResponse of(String accessToken) {
            return new TokenResponse(accessToken);
        }
    }
}

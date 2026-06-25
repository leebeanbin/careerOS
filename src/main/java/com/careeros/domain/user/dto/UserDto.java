package com.careeros.domain.user.dto;

import com.careeros.domain.user.entity.User;
import com.careeros.domain.user.entity.UserRole;
import com.careeros.domain.user.entity.UserStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

public class UserDto {

    public record ProfileResponse(
            Long userId,
            String email,
            String name,
            String profileImageUrl,
            String status,
            LocalDateTime createdAt
    ) {
        public static ProfileResponse from(User user) {
            return new ProfileResponse(
                    user.getId(),
                    user.getEmail(),
                    user.getName(),
                    user.getProfileImageUrl(),
                    user.getStatus().name(),
                    user.getCreatedAt()
            );
        }
    }

    public record UpdateRequest(
            @NotBlank @Size(max = 100) String name,
            String profileImageUrl
    ) {}

    public record UpdateResponse(
            Long userId,
            String name
    ) {
        public static UpdateResponse from(User user) {
            return new UpdateResponse(user.getId(), user.getName());
        }
    }

    public record AdminUserResponse(
            Long id,
            String email,
            String name,
            String status,
            String role,
            LocalDateTime createdAt,
            LocalDateTime updatedAt
    ) {
        public static AdminUserResponse from(User user) {
            return new AdminUserResponse(
                    user.getId(),
                    user.getEmail(),
                    user.getName(),
                    user.getStatus().name(),
                    user.getRole().name(),
                    user.getCreatedAt(),
                    user.getUpdatedAt()
            );
        }
    }

    public record UpdateRoleRequest(
            @NotNull UserRole role
    ) {}

    public record UpdateStatusRequest(
            @NotNull UserStatus status
    ) {}
}

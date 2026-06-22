package com.careeros.domain.user.dto;

import com.careeros.domain.user.entity.User;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

public class UserDto {

    public record ProfileResponse(
            Long userId,
            String email,
            String name,
            String status,
            LocalDateTime createdAt
    ) {
        public static ProfileResponse from(User user) {
            return new ProfileResponse(
                    user.getId(),
                    user.getEmail(),
                    user.getName(),
                    user.getStatus().name(),
                    user.getCreatedAt()
            );
        }
    }

    public record UpdateRequest(
            @NotBlank @Size(max = 100) String name
    ) {}

    public record UpdateResponse(
            Long userId,
            String name
    ) {
        public static UpdateResponse from(User user) {
            return new UpdateResponse(user.getId(), user.getName());
        }
    }
}

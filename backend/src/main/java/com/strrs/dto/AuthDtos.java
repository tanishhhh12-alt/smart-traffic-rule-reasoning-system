package com.strrs.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

public final class AuthDtos {

    private AuthDtos() {
    }

    public record RegisterRequest(
            @NotBlank(message = "Name is required")
            @Size(min = 2, max = 100, message = "Name must be 2-100 characters")
            String name,

            @NotBlank(message = "Email is required")
            @Email(message = "Enter a valid email address")
            @Size(max = 150)
            String email,

            @NotBlank(message = "Password is required")
            @Pattern(
                    regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d).{8,64}$",
                    message = "Password must be 8-64 characters and include upper case, lower case and a digit"
            )
            String password,

            @NotBlank(message = "Please confirm your password")
            String confirmPassword,

            @NotNull(message = "You must accept the educational disclaimer")
            @AssertTrue(message = "You must accept the educational disclaimer")
            Boolean acceptedDisclaimer
    ) {
    }

    public record LoginRequest(
            @NotBlank(message = "Email is required")
            @Email(message = "Enter a valid email address")
            String email,

            @NotBlank(message = "Password is required")
            String password
    ) {
    }

    public record RefreshRequest(String refreshToken) {
    }

    public record UserSummary(
            Long id,
            String name,
            String email,
            String role,
            String preferredLanguage,
            boolean active,
            LocalDateTime createdAt
    ) {
    }

    public record AuthResponse(
            String accessToken,
            String tokenType,
            long expiresInSeconds,
            UserSummary user
    ) {
    }

    public record ProfileResponse(
            Long id,
            String name,
            String email,
            String role,
            String preferredLanguage,
            boolean active,
            LocalDateTime createdAt
    ) {
    }

    public record ProfileUpdateRequest(
            @NotBlank(message = "Name is required")
            @Size(min = 2, max = 100, message = "Name must be 2-100 characters")
            String name,

            @NotBlank(message = "Email is required")
            @Email(message = "Enter a valid email address")
            String email,

            @Size(max = 10)
            String preferredLanguage
    ) {
    }

    public record PasswordChangeRequest(
            @NotBlank(message = "Current password is required")
            String currentPassword,

            @NotBlank(message = "New password is required")
            @Pattern(
                    regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d).{8,64}$",
                    message = "Password must be 8-64 characters and include upper case, lower case and a digit"
            )
            String newPassword,

            @NotBlank(message = "Please confirm the new password")
            String confirmPassword
    ) {
    }
}

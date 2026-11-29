package com.progress.lunchledger.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

public final class AuthDtos {

    private AuthDtos() {
    }

    public static final String USERNAME_REGEX = "^[a-zA-Z0-9._-]{3,40}$";
    public static final String USERNAME_MESSAGE = "Username must be 3–40 characters: letters, numbers, dot, dash or underscore";

    public record RegisterRequest(
            @NotBlank(message = "Username is required")
            @Pattern(regexp = USERNAME_REGEX, message = USERNAME_MESSAGE) String username,
            @NotBlank(message = "Email is required") @Email(message = "Enter a valid email") @Size(max = 255) String email,
            @NotBlank(message = "Name is required") @Size(max = 120) String fullName,
            @NotBlank(message = "Password is required") @Size(min = 6, max = 100, message = "Password must be at least 6 characters") String password) {
    }

    public record LoginRequest(
            @NotBlank(message = "Enter your username or email") String identifier,
            @NotBlank(message = "Enter your password") String password) {
    }

    public record UpdateProfileRequest(
            @NotBlank(message = "Username is required")
            @Pattern(regexp = USERNAME_REGEX, message = USERNAME_MESSAGE) String username,
            @NotBlank(message = "Name is required") @Size(max = 120) String fullName) {
    }

    public record ChangePasswordRequest(
            String currentPassword,
            @NotBlank(message = "New password is required") @Size(min = 6, max = 100, message = "Password must be at least 6 characters") String newPassword) {
    }

    public record MeResponse(Long id, String username, String email, String fullName, String avatarUrl,
                             List<String> roles, boolean hasPassword, List<String> linkedProviders) {
    }

    public record AuthResponse(String token, MeResponse user) {
    }

    public record ProvidersResponse(List<String> providers) {
    }
}

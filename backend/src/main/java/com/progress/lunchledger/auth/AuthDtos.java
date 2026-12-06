package com.progress.lunchledger.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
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

    public static final String CODE_REGEX = "^\\d{6}$";
    public static final String CODE_MESSAGE = "Enter the 6-digit code from the email";

    public record ResendCodeRequest(
            @NotBlank(message = "Email is required") @Email(message = "Enter a valid email") @Size(max = 255) String email) {
    }

    public record VerifyRegistrationRequest(
            @NotBlank(message = "Email is required") @Email(message = "Enter a valid email") @Size(max = 255) String email,
            @NotBlank(message = CODE_MESSAGE) @Pattern(regexp = CODE_REGEX, message = CODE_MESSAGE) String code) {
    }

    public record ForgotPasswordRequest(
            @NotBlank(message = "Enter your username or email") @Size(max = 255) String identifier) {
    }

    public record ResetPasswordRequest(
            @NotBlank(message = "Enter your username or email") @Size(max = 255) String identifier,
            @NotBlank(message = CODE_MESSAGE) @Pattern(regexp = CODE_REGEX, message = CODE_MESSAGE) String code,
            @NotBlank(message = "New password is required") @Size(min = 6, max = 100, message = "Password must be at least 6 characters") String newPassword) {
    }

    /**
     * A code was sent (or, for a password reset, may have been: the answer is the same whether or not
     * the account exists, so {@code email} is left out there).
     *
     * @param email            where the sign-up code went
     * @param expiresInSeconds how long the code works
     * @param resendInSeconds  when the user may ask for another one
     */
    public record CodeSentResponse(String email, long expiresInSeconds, long resendInSeconds) {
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

    /** {@code activityEmails}: email me when a friend records a lunch, payment or handover that involves me. */
    public record EmailPreferencesRequest(@NotNull(message = "Choose on or off") Boolean activityEmails) {
    }

    public record ChangePasswordRequest(
            String currentPassword,
            @NotBlank(message = "New password is required") @Size(min = 6, max = 100, message = "Password must be at least 6 characters") String newPassword) {
    }

    public record MeResponse(Long id, String username, String email, String fullName, String avatarUrl,
                             List<String> roles, boolean hasPassword, List<String> linkedProviders,
                             boolean activityEmails) {
    }

    public record AuthResponse(String token, MeResponse user) {
    }

    public record ProvidersResponse(List<String> providers) {
    }
}

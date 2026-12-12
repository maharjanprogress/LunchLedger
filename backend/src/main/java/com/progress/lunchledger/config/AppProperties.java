package com.progress.lunchledger.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;

@ConfigurationProperties(prefix = "app")
public record AppProperties(
        String timezone,
        String frontendUrl,
        List<String> corsAllowedOrigins,
        Jwt jwt,
        Seed seed,
        OAuth oauth,
        Mail mail,
        EmailCodes emailCodes,
        Gmail gmail,
        Uploads uploads
) {

    /**
     * Gmail payment tracking. Available only when Google sign-in is configured and {@code tokenKey} is set:
     * refresh tokens are encrypted with it, so it must stay the same across restarts and instances.
     *
     * @param tokenKey         secret for encrypting stored Gmail refresh tokens (GMAIL_TOKEN_KEY)
     * @param schedulerEnabled run the background sync on this instance (off in tests)
     * @param maxAutoAmount    larger amounts are never credited automatically; they go to review
     */
    public record Gmail(String tokenKey, boolean schedulerEnabled, BigDecimal maxAutoAmount) {
        public boolean hasTokenKey() {
            return tokenKey != null && !tokenKey.isBlank();
        }
    }

    /** Where uploaded files (payment QR images) are kept. In Docker this is a mounted volume. */
    public record Uploads(String dir) {
    }

    /** Email requests for the mail service. With {@code enabled=false} nothing is published (e.g. no Kafka locally). */
    public record Mail(boolean enabled, String topic) {
    }

    /**
     * One-time codes sent by email (sign-up, password reset).
     *
     * @param ttl         how long a code works
     * @param maxAttempts wrong tries before a code is voided
     * @param resendWait  minimum time between two codes to the same address
     * @param maxPerHour  most codes sent to one address in an hour
     */
    public record EmailCodes(Duration ttl, int maxAttempts, Duration resendWait, int maxPerHour) {
    }

    public record Jwt(String secret, long expirationHours) {
    }

    public record Seed(String username, String password, String email, String fullName) {
    }

    public record OAuth(Client google, Client github) {
    }

    public record Client(String clientId, String clientSecret) {
        public boolean isConfigured() {
            return clientId != null && !clientId.isBlank() && clientSecret != null && !clientSecret.isBlank();
        }
    }
}

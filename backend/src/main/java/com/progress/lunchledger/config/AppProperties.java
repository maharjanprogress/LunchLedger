package com.progress.lunchledger.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@ConfigurationProperties(prefix = "app")
public record AppProperties(
        String timezone,
        String frontendUrl,
        List<String> corsAllowedOrigins,
        Jwt jwt,
        Seed seed,
        OAuth oauth,
        Mail mail
) {

    /** Email requests for the mail service. With {@code enabled=false} nothing is published (e.g. no Kafka locally). */
    public record Mail(boolean enabled, String topic) {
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

package com.progress.mailservice.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "mail")
public record MailProperties(
        /* Topic the backend publishes email requests to. Failed messages go to "<topic>.DLT". */
        String topic,
        /* Sender, e.g. "LunchLedger <noreply@progress.com.np>". The domain must be verified in Resend. */
        String from,
        Resend resend,
        Retry retry
) {

    public String deadLetterTopic() {
        return topic + ".DLT";
    }

    /** Without an API key the service only logs emails, so local runs never send real mail. */
    public record Resend(String apiKey, String baseUrl, Duration connectTimeout, Duration readTimeout) {
        public boolean isConfigured() {
            return apiKey != null && !apiKey.isBlank();
        }
    }

    /** Back-off for temporary failures (Resend down, rate limited). After the last retry the message goes to the DLT. */
    public record Retry(Duration initialInterval, double multiplier, Duration maxInterval, int maxRetries) {
    }
}

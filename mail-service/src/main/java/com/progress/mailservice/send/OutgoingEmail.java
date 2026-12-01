package com.progress.mailservice.send;

/** A rendered email, ready to hand to the provider. */
public record OutgoingEmail(
        String idempotencyKey,
        String template,
        String from,
        String to,
        String subject,
        String html,
        String text
) {
}

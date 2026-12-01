package com.progress.lunchledger.notification;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * An email for the mail service to send, published as JSON on the email topic. The mail service has a
 * copy of this record (mail-service/.../EmailMessage.java); keep the two in step.
 *
 * @param id        unique per email; the mail service uses it so the same email is never sent twice
 * @param template  which email, e.g. {@code friend-request-received} (the mail service owns the wording)
 * @param to        recipient address
 * @param data      the template's values
 * @param createdAt when it was queued
 */
public record EmailMessage(String id, String template, String to, Map<String, String> data, Instant createdAt) {

    public static EmailMessage create(String template, String to, Map<String, String> data) {
        return new EmailMessage(UUID.randomUUID().toString(), template, to, Map.copyOf(data), Instant.now());
    }
}

package com.progress.mailservice;

import java.time.Instant;
import java.util.Map;

/**
 * One email to send, as published on the email topic (JSON). The backend has a copy of this record;
 * keep the two in step.
 *
 * @param id        unique per email. It is also the Resend idempotency key, so a message that is
 *                  delivered twice is only sent once.
 * @param template  which email to send, e.g. {@code friend-request-received}
 * @param to        recipient address
 * @param data      the template's values (all strings)
 * @param createdAt when the backend created it
 */
public record EmailMessage(String id, String template, String to, Map<String, String> data, Instant createdAt) {
}

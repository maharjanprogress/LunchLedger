package com.progress.lunchledger.auth.code;

import com.progress.lunchledger.common.ApiException;
import com.progress.lunchledger.config.AppProperties;
import com.progress.lunchledger.notification.EmailMessage;
import com.progress.lunchledger.notification.EmailNotSentException;
import com.progress.lunchledger.notification.EmailPublisher;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

/**
 * The code emails. Unlike the friend emails these wait for Kafka, so the user hears straight away if
 * the email could not be sent. With mail turned off (local runs without Kafka) the code is written to
 * the log instead, so sign-up and reset can still be tried.
 */
@Slf4j
@Component
@RequiredArgsConstructor
class CodeEmails {

    static final String VERIFY_EMAIL = "email-verification";
    static final String PASSWORD_RESET = "password-reset";

    private final EmailPublisher publisher;
    private final AppProperties props;

    void sendVerification(String to, String recipientName, String code, Instant expiresAt) {
        send(VERIFY_EMAIL, to, Map.of("recipientName", recipientName), code, expiresAt);
    }

    void sendPasswordReset(String to, String recipientName, String username, String code, Instant expiresAt) {
        send(PASSWORD_RESET, to, Map.of("recipientName", recipientName, "username", username), code, expiresAt);
    }

    private void send(String template, String to, Map<String, String> extra, String code, Instant expiresAt) {
        String app = props.frontendUrl().replaceAll("/+$", "");
        Map<String, String> data = new HashMap<>(extra);
        data.put("code", code);
        data.put("expiresInMinutes", String.valueOf(Math.max(1, props.emailCodes().ttl().toMinutes())));
        // The mail service skips the email once this has passed (e.g. after a long Kafka outage).
        data.put("expiresAt", expiresAt.toString());
        data.put("appUrl", app);
        try {
            if (!publisher.publishNow(EmailMessage.create(template, to, data))) {
                log.warn("Mail is disabled, so here is the {} code for {}: {}", template, to, code);
            }
        } catch (EmailNotSentException e) {
            throw ApiException.unavailable("We couldn't send the email right now. Please try again in a moment.");
        }
    }
}

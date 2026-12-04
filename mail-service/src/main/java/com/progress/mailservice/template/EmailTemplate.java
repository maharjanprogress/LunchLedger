package com.progress.mailservice.template;

import com.progress.mailservice.InvalidMessageException;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * The emails this service knows. Each key has templates/email/&lt;key&gt;.html and .txt.
 * To add one: add a constant here, its two templates, and publish messages with its key from the backend.
 */
public enum EmailTemplate {

    /** To the person who received a friend request. */
    FRIEND_REQUEST_RECEIVED("friend-request-received", Fields.FRIEND,
            d -> d.get("actorName") + " sent you a friend request"),

    /** To the person who sent the request, once the other person accepts. */
    FRIEND_REQUEST_ACCEPTED("friend-request-accepted", Fields.FRIEND,
            d -> d.get("actorName") + " accepted your friend request"),

    /** The code that finishes a sign-up. The code is in the subject so it shows in the notification. */
    EMAIL_VERIFICATION("email-verification", Fields.CODE,
            d -> d.get("code") + " is your LunchLedger verification code"),

    /** The code that lets the account's owner set a new password. */
    PASSWORD_RESET("password-reset", Fields.RESET,
            d -> d.get("code") + " is your LunchLedger password reset code");

    private final String key;
    private final List<String> requiredFields;
    private final Function<Map<String, String>, String> subject;

    EmailTemplate(String key, List<String> requiredFields, Function<Map<String, String>, String> subject) {
        this.key = key;
        this.requiredFields = requiredFields;
        this.subject = subject;
    }

    public String key() {
        return key;
    }

    public List<String> requiredFields() {
        return requiredFields;
    }

    public String subject(Map<String, String> data) {
        return subject.apply(data);
    }

    public static EmailTemplate fromKey(String key) {
        return Arrays.stream(values())
                .filter(t -> t.key.equals(key))
                .findFirst()
                .orElseThrow(() -> new InvalidMessageException("Unknown email template '" + key + "'"));
    }

    private static final class Fields {
        /** The recipient is the person the email goes to; the actor is the friend who sent or accepted. */
        static final List<String> FRIEND = List.of(
                "recipientName", "actorId", "actorName", "actorUsername", "actionUrl", "appUrl");

        /** {@code expiresAt} (ISO-8601 instant): after it the code is useless, so the email is skipped. */
        static final List<String> CODE = List.of("recipientName", "code", "expiresInMinutes", "expiresAt", "appUrl");

        static final List<String> RESET = List.of(
                "recipientName", "username", "code", "expiresInMinutes", "expiresAt", "appUrl");
    }
}
